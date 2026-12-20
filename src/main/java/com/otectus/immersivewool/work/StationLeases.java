package com.otectus.immersivewool.work;

import com.otectus.immersivewool.blockentity.StationBlockEntity;
import com.otectus.immersivewool.config.ServerConfig;
import com.otectus.immersivewool.network.packet.OperatorPosePacket;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Server registry managing active operator focus leases across all textile stations. */
public final class StationLeases {
    private static final Map<StationLease.Key, StationLease> BY_STATION = new HashMap<>();
    private static final Map<UUID, StationLease> BY_PLAYER = new HashMap<>();
    private static final Map<UUID, ServerPlayer> DETACHED_PLAYERS = new HashMap<>();

    private StationLeases() {}

    /** Registers a synthetic ServerPlayer used inside GameTests without adding it to PlayerList. */
    public static synchronized void attachDetachedPlayer(ServerPlayer player) {
        if (player != null) {
            DETACHED_PLAYERS.put(player.getUUID(), player);
        }
    }

    @Nullable
    private static ServerPlayer resolvePlayer(@Nullable MinecraftServer server, UUID id) {
        if (server != null) {
            ServerPlayer listed = server.getPlayerList().getPlayer(id);
            if (listed != null) return listed;
        }
        ServerPlayer detached = DETACHED_PLAYERS.get(id);
        if (detached != null && !detached.isRemoved() && !detached.hasDisconnected()) {
            return detached;
        }
        DETACHED_PLAYERS.remove(id);
        return null;
    }

    public static synchronized boolean acquire(ServerPlayer player, StationBlockEntity station, String shotHint) {
        if (player == null || station == null || !(station.getLevel() instanceof ServerLevel level)) return false;
        if (!WorkRules.canInteract(player, station)) {
            WorkNet.sendNotice(player, station.getBlockPos(), "immersive_wool.notice.too_far", "", true);
            return false;
        }

        BlockPos pos = station.getBlockPos().immutable();
        StationLease.Key key = new StationLease.Key(level.dimension(), pos);
        long now = level.getGameTime();

        StationLease existing = BY_STATION.get(key);
        if (existing != null && !existing.playerId().equals(player.getUUID())) {
            ServerPlayer holder = resolvePlayer(level.getServer(), existing.playerId());
            if (isLeaseStillValid(level.getServer(), existing, holder)) {
                WorkNet.sendNotice(player, pos, "immersive_wool.notice.station_busy", existing.playerName(), true);
                return false;
            }
            revokeInternal(level.getServer(), existing, "stale_holder");
            existing = null;
        }

        StationLease previousPlayerLease = BY_PLAYER.get(player.getUUID());
        if (previousPlayerLease != null && !previousPlayerLease.key().equals(key)) {
            revokeInternal(level.getServer(), previousPlayerLease, "switched_station");
        }

        if (existing != null && existing.instanceId() == station.instanceId()) {
            existing.touchHeartbeat(now);
            station.onOperatorFocused(player);
            WorkNet.sendFocus(player, true, pos, station.instanceId(), shotHint);
            return true;
        }

        if (existing != null) {
            revokeInternal(level.getServer(), existing, "instance_changed");
        }

        StationLease lease = new StationLease(key, player.getUUID(), player.getGameProfile().getName(),
                station.instanceId(), now);
        BY_STATION.put(key, lease);
        BY_PLAYER.put(player.getUUID(), lease);
        station.onOperatorFocused(player);
        WorkNet.sendFocus(player, true, pos, station.instanceId(), shotHint);
        WorkNet.broadcastPose(level, pos, player.getUUID(), true, "idle", 0, 0f, 0f);
        return true;
    }

    @Nullable
    public static synchronized StationLease getForPlayer(ServerPlayer player) {
        return player == null ? null : BY_PLAYER.get(player.getUUID());
    }

    @Nullable
    public static synchronized StationLease getForStation(Level level, BlockPos pos) {
        if (level == null || pos == null) return null;
        return BY_STATION.get(new StationLease.Key(level.dimension(), pos));
    }

    public static synchronized boolean isFocusedBy(ServerPlayer player, StationBlockEntity station) {
        if (player == null || station == null || station.getLevel() == null) return false;
        StationLease lease = BY_STATION.get(new StationLease.Key(station.getLevel().dimension(), station.getBlockPos()));
        return lease != null
                && lease.playerId().equals(player.getUUID())
                && lease.instanceId() == station.instanceId();
    }

    public static synchronized boolean isFocusedByOther(ServerPlayer player, StationBlockEntity station) {
        if (station == null || station.getLevel() == null) return false;
        StationLease lease = BY_STATION.get(new StationLease.Key(station.getLevel().dimension(), station.getBlockPos()));
        if (lease == null) return false;
        return player == null || !lease.playerId().equals(player.getUUID());
    }

    public static synchronized String holderName(Level level, BlockPos pos) {
        StationLease lease = getForStation(level, pos);
        return lease == null ? "" : lease.playerName();
    }

    public static synchronized void release(ServerPlayer player, String reason) {
        if (player == null) return;
        StationLease lease = BY_PLAYER.get(player.getUUID());
        if (lease != null) {
            revokeInternal(player.getServer(), lease, reason);
        }
    }

    public static synchronized void releaseStation(Level level, BlockPos pos, long instanceId, String reason) {
        if (level == null || pos == null) return;
        StationLease lease = BY_STATION.get(new StationLease.Key(level.dimension(), pos));
        if (lease != null && (instanceId == 0L || lease.instanceId() == instanceId)) {
            revokeInternal(level.getServer(), lease, reason);
        }
    }

    public static synchronized void updatePose(ServerPlayer player, OperatorPosePacket pkt) {
        StationLease lease = BY_PLAYER.get(player.getUUID());
        if (lease == null || !lease.pos().equals(pkt.pos()) || lease.instanceId() != pkt.instanceId()) return;
        if (!(player.level() instanceof ServerLevel level) || !level.dimension().equals(lease.dimension())) return;
        long now = level.getGameTime();
        lease.touchHeartbeat(now);
        float p0 = Math.max(-2f, Math.min(2f, pkt.param0()));
        float p1 = Math.max(-2f, Math.min(2f, pkt.param1()));
        if (lease.updatePose(now, pkt.zone(), pkt.poseFlags(), p0, p1)) {
            WorkNet.broadcastPose(level, pkt.pos(), player.getUUID(), true, lease.poseZone(), lease.poseFlags(), p0, p1);
        }
    }

    public static synchronized void tick(MinecraftServer server) {
        if (server == null || BY_STATION.isEmpty()) return;
        List<StationLease> snapshot = new ArrayList<>(BY_STATION.values());
        for (StationLease lease : snapshot) {
            ServerPlayer holder = resolvePlayer(server, lease.playerId());
            if (!isLeaseStillValid(server, lease, holder)) {
                String reason = determineReason(server, lease, holder);
                revokeInternal(server, lease, reason);
            }
        }
    }

    public static synchronized void clear() {
        BY_STATION.clear();
        BY_PLAYER.clear();
        DETACHED_PLAYERS.clear();
    }

    private static boolean isLeaseStillValid(MinecraftServer server, StationLease lease, @Nullable ServerPlayer holder) {
        if (server == null || holder == null || !holder.isAlive() || holder.isSpectator()) return false;
        ResourceKey<Level> dim = lease.dimension();
        if (!holder.level().dimension().equals(dim)) return false;
        ServerLevel level = server.getLevel(dim);
        if (level == null || !level.isLoaded(lease.pos())) return false;
        if (!(level.getBlockEntity(lease.pos()) instanceof StationBlockEntity station)) return false;
        if (station.isRemoved() || station.instanceId() != lease.instanceId()) return false;

        double maxDist = WorkRules.maxReach() + 1.0;
        if (holder.getEyePosition().distanceToSqr(lease.pos().getX() + 0.5, lease.pos().getY() + 0.5, lease.pos().getZ() + 0.5) > maxDist * maxDist) {
            return false;
        }
        return level.getGameTime() - lease.lastActivityTick() <= ServerConfig.leaseIdleTicks();
    }

    private static String determineReason(MinecraftServer server, StationLease lease, @Nullable ServerPlayer holder) {
        if (holder == null) return "disconnected";
        if (!holder.isAlive()) return "player_died";
        if (!holder.level().dimension().equals(lease.dimension())) return "dimension_changed";
        ServerLevel level = server == null ? null : server.getLevel(lease.dimension());
        if (level == null || !level.isLoaded(lease.pos())) return "chunk_unloaded";
        if (!(level.getBlockEntity(lease.pos()) instanceof StationBlockEntity st) || st.instanceId() != lease.instanceId()) {
            return "station_removed";
        }
        if (level.getGameTime() - lease.lastActivityTick() > ServerConfig.leaseIdleTicks()) {
            return "idle_timeout";
        }
        return "distance";
    }

    private static void revokeInternal(@Nullable MinecraftServer server, StationLease lease, String reason) {
        BY_STATION.remove(lease.key());
        StationLease currentPlayer = BY_PLAYER.get(lease.playerId());
        if (currentPlayer == lease) {
            BY_PLAYER.remove(lease.playerId());
        }

        ServerPlayer holder = resolvePlayer(server, lease.playerId());
        ServerLevel level = server == null ? null : server.getLevel(lease.dimension());

        if (level != null && level.isLoaded(lease.pos()) && level.getBlockEntity(lease.pos()) instanceof StationBlockEntity station) {
            station.onOperatorReleased(holder, reason);
        }
        if (level != null && level.isLoaded(lease.pos())) {
            WorkNet.broadcastPose(level, lease.pos(), lease.playerId(), false, "", 0, 0f, 0f);
        }
        if (holder != null && !"disconnected".equals(reason)) {
            WorkNet.sendFocus(holder, false, lease.pos(), lease.instanceId(), reason);
        }
    }
}
