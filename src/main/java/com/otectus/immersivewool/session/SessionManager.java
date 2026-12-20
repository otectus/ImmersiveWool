package com.otectus.immersivewool.session;

import com.otectus.immersivewool.ImmersiveWool;
import com.otectus.immersivewool.api.ImmersiveWoolAPI;
import com.otectus.immersivewool.blockentity.ActiveStationBlockEntity;
import com.otectus.immersivewool.blockentity.StationBlockEntity;
import com.otectus.immersivewool.config.EffectiveSettings;
import com.otectus.immersivewool.config.ServerConfig;
import com.otectus.immersivewool.job.JobState;
import com.otectus.immersivewool.job.Operation;
import com.otectus.immersivewool.job.TextileJob;
import com.otectus.immersivewool.menu.StationMenu;
import com.otectus.immersivewool.minigame.SimMath;
import com.otectus.immersivewool.minigame.TextileSimulation;
import com.otectus.immersivewool.network.ModNetwork;
import com.otectus.immersivewool.network.packet.SessionControlPacket;
import com.otectus.immersivewool.network.packet.SessionEndPacket;
import com.otectus.immersivewool.network.packet.SessionInputPacket;
import com.otectus.immersivewool.network.packet.SessionSnapshotPacket;
import com.otectus.immersivewool.network.packet.SessionStartPacket;
import com.otectus.immersivewool.station.Notice;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Server authority for both skill interactions (spec 12 and 13). One active session per player and per station. The
 * simulation advances in fixed 50 ms steps, at most one per server tick, a small playout buffer behind the controller's
 * input (three ticks, up to six with measured latency); missing frames are neutral. Clients send intent only: held
 * controls per step, pause, resume, seal and cancel. Outcomes, costs and output never come from a client.
 *
 * <p>Every interruption seals the job at its authoritative state: closing the screen, disconnecting, dying, leaving
 * reach, changing dimension, the chunk unloading, the station breaking, the server stopping and a data reload.
 * Resuming restores the same seed and state behind a short unscored count-in.
 */
public final class SessionManager {
    private static final int MAX_PACKETS_PER_TICK = 4;
    private static final int MAX_VIOLATIONS = 32;
    private static final int MAX_PAUSES = 64;
    private static final double MAX_DISTANCE_SQR = 8.0 * 8.0;

    private static final Map<UUID, ActiveSession> BY_PLAYER = new HashMap<>();
    private static final Map<GlobalPos, ActiveSession> BY_STATION = new HashMap<>();
    private static final Map<UUID, int[]> ASSIST_REQUESTS = new HashMap<>();
    /** GameTest support only: detached players (never logged in) that may control a session. Empty in play. */
    private static final Map<UUID, ServerPlayer> DETACHED = new HashMap<>();
    private static int nextId = ThreadLocalRandom.current().nextInt(1, 1 << 20);

    // ------------------------------------------------------------------------------------------------- queries

    public static boolean hasSession(ServerPlayer player) {
        return BY_PLAYER.containsKey(player.getUUID());
    }

    public static boolean isControlled(StationBlockEntity station) {
        return station.getLevel() != null && BY_STATION.containsKey(GlobalPos.of(station.getLevel().dimension(), station.getBlockPos()));
    }

    public static boolean controls(ServerPlayer player, StationBlockEntity station) {
        ActiveSession session = BY_PLAYER.get(player.getUUID());
        return session != null && station.getLevel() != null
                && session.station.equals(GlobalPos.of(station.getLevel().dimension(), station.getBlockPos()));
    }

    @Nullable
    public static String controllerName(StationBlockEntity station) {
        if (station.getLevel() == null) return null;
        ActiveSession session = BY_STATION.get(GlobalPos.of(station.getLevel().dimension(), station.getBlockPos()));
        return session == null ? null : session.controllerName;
    }

    @Nullable
    public static ActiveSession sessionOf(ServerPlayer player) {
        return BY_PLAYER.get(player.getUUID());
    }

    public static List<ActiveSession> sessions() {
        return List.copyOf(BY_PLAYER.values());
    }

    /** Server-approved assistance for a player: their request or a provider, capped by the server config. */
    public static int approvedAssist(@Nullable ServerPlayer player, Operation operation) {
        if (player == null) return SimMath.ASSIST_NONE;
        int[] request = ASSIST_REQUESTS.getOrDefault(player.getUUID(), new int[]{SimMath.ASSIST_NONE, 0});
        int requested = Math.max(request[0], ImmersiveWoolAPI.providedAssist(player, operation));
        return EffectiveSettings.server().approveAssist(requested, request[1] != 0);
    }

    /** GameTest support: lets a detached test player (not in the player list) control sessions. Never used in play. */
    public static void attachDetachedPlayer(ServerPlayer player) {
        DETACHED.put(player.getUUID(), player);
    }

    public static void detachPlayer(UUID id) {
        DETACHED.remove(id);
    }

    @Nullable
    private static ServerPlayer lookup(MinecraftServer server, UUID id) {
        ServerPlayer player = server.getPlayerList().getPlayer(id);
        return player != null ? player : DETACHED.get(id);
    }

    // -------------------------------------------------------------------------------------------- lifecycle

    /**
     * Opens a session for a reserved or sealed job. The controller must have this station's screen open. Returns a
     * refusal (nothing changed) or null.
     */
    @Nullable
    public static Notice begin(ServerPlayer player, ActiveStationBlockEntity station, TextileJob job, boolean resumed) {
        if (BY_PLAYER.containsKey(player.getUUID())) return Notice.of("session.already");
        GlobalPos key = GlobalPos.of(player.level().dimension(), station.getBlockPos());
        ActiveSession existing = BY_STATION.get(key);
        if (existing != null) return Notice.of("in_use", existing.controllerName);
        if (!(player.containerMenu instanceof StationMenu menu) || menu.station() != station) return Notice.of("session.open_station");
        TextileSimulation sim;
        int countIn;
        try {
            sim = ActiveSession.simulation(job.operation, job.params, job.seed, job.assist);
            if (job.simState.length > 0) sim.loadState(job.simState);
            countIn = ActiveSession.countIn(job.operation, job.params, resumed);
        } catch (IllegalArgumentException e) {
            ImmersiveWool.LOGGER.warn("Immersive Wool: job {} at {} has an unreadable session snapshot ({}); it stays sealed", job.id, key, e.getMessage());
            return Notice.of("session.bad_state");
        }
        int resumeCountIn = ActiveSession.countIn(job.operation, job.params, true);
        ActiveSession session = new ActiveSession(nextId++, player.getUUID(), player.getGameProfile().getName(), key,
                job.id, job.operation, sim, countIn, resumeCountIn);
        BY_PLAYER.put(player.getUUID(), session);
        BY_STATION.put(key, session);
        job.state = sim.step() == 0 && !job.workStarted ? JobState.COUNT_IN : JobState.RUNNING;
        if (job.starter != null && !job.starter.equals(player.getUUID())) job.finisher = player.getUUID();
        station.sessionVisual(session.controllerName, session.visual());
        station.markVisualDirty();
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new SessionStartPacket(station.getBlockPos(),
                session.id, job.operation, job.seed, job.params, sim.saveState(), job.assist, countIn, resumed,
                job.starter != null && !job.starter.equals(player.getUUID())));
        if (ServerConfig.SPEC.isLoaded() && ServerConfig.DEBUG_VERBOSE.get()) {
            ImmersiveWool.LOGGER.info("Immersive Wool session {} {} by {} at {} (resumed={})", session.id, job.operation, session.controllerName, key, resumed);
        }
        return null;
    }

    /** Server tick: validate, advance and finish sessions. */
    public static void tick(MinecraftServer server) {
        if (BY_PLAYER.isEmpty()) return;
        for (ActiveSession session : new ArrayList<>(BY_PLAYER.values())) {
            ServerPlayer player = lookup(server, session.controller);
            ActiveStationBlockEntity station = stationOf(server, session);
            String invalid = validate(session, player, station);
            if (invalid != null) {
                seal(session, station, player, invalid);
                continue;
            }
            step(session, player, station);
        }
    }

    @Nullable
    private static String validate(ActiveSession session, @Nullable ServerPlayer player, @Nullable ActiveStationBlockEntity station) {
        if (player == null || player.hasDisconnected()) return "controller_left";
        if (station == null) return "station_missing";
        if (player.isDeadOrDying() || player.isRemoved()) return "controller_left";
        if (!player.level().dimension().equals(session.station.dimension())) return "dimension";
        if (player.distanceToSqr(session.station.pos().getCenter()) > MAX_DISTANCE_SQR) return "distance";
        if (!(player.containerMenu instanceof StationMenu menu) || menu.station() != station) return "menu_closed";
        TextileJob job = station.job();
        if (job == null || !job.id.equals(session.jobId)) return "job_missing";
        return null;
    }

    private static void step(ActiveSession session, ServerPlayer player, ActiveStationBlockEntity station) {
        if (session.paused) return;
        if (session.countIn > 0) {
            session.countIn--;
            if (session.countIn == 0) station.markRunning(player);
            return;
        }
        TextileJob job = station.job();
        session.elapsed++;
        session.buffer = Math.max(ActiveSession.MIN_BUFFER, Math.min(ActiveSession.MAX_BUFFER, 2 + (player.latency + 49) / 50));
        int due = session.elapsed - session.buffer;
        // At most a couple of steps per tick: a stalled server slows the session rather than skipping it.
        int budget = 2;
        while (session.sim.step() < due && !session.sim.finished() && budget-- > 0) {
            session.sim.advance(session.take(session.sim.step()));
            if (!job.workStarted && session.sim.scoredWorkStarted()) job.workStarted = true;
        }
        if (session.sim.finished()) {
            finish(session, player, station);
            return;
        }
        if (session.elapsed % 5 == 0) {
            ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                    new SessionSnapshotPacket(session.id, session.sim.step(), session.sim.saveState(), session.paused, session.buffer));
        }
        if (session.elapsed % 4 == 0) station.sessionVisual(session.controllerName, session.visual());
    }

    private static void finish(ActiveSession session, ServerPlayer player, ActiveStationBlockEntity station) {
        remove(session);
        SessionResult result = station.completeActive(player, session.sim.score(), session.sim.saveState());
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new SessionEndPacket(session.id, SessionEndPacket.COMPLETED, result == null ? "session.ended" : "", result));
    }

    private static void seal(ActiveSession session, @Nullable ActiveStationBlockEntity station, @Nullable ServerPlayer player, String reason) {
        remove(session);
        if (station != null && station.job() != null && station.job().id.equals(session.jobId)) {
            station.seal(session.sim.saveState(), session.sim.scoredWorkStarted());
        }
        if (player != null && !player.hasDisconnected()) {
            ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                    new SessionEndPacket(session.id, SessionEndPacket.SEALED, "sealed." + reason, null));
        }
        if (ServerConfig.SPEC.isLoaded() && ServerConfig.DEBUG_VERBOSE.get()) {
            ImmersiveWool.LOGGER.info("Immersive Wool session {} sealed: {}", session.id, reason);
        }
    }

    private static void remove(ActiveSession session) {
        BY_PLAYER.remove(session.controller, session);
        BY_STATION.remove(session.station, session);
    }

    @Nullable
    private static ActiveStationBlockEntity stationOf(MinecraftServer server, ActiveSession session) {
        ServerLevel level = server.getLevel(session.station.dimension());
        if (level == null) return null;
        BlockPos pos = session.station.pos();
        if (!level.isLoaded(pos)) return null; // never load a chunk for a session
        BlockEntity be = level.getBlockEntity(pos);
        return be instanceof ActiveStationBlockEntity station && !station.isRemoved() ? station : null;
    }

    // ------------------------------------------------------------------------------------ seal entry points

    /** A station is being removed or unloaded: seal its session first so the ledger holds the latest state. */
    public static void sealStation(StationBlockEntity station, String reason) {
        if (station.getLevel() == null || station.getLevel().isClientSide()) return;
        ActiveSession session = BY_STATION.get(GlobalPos.of(station.getLevel().dimension(), station.getBlockPos()));
        if (session == null) return;
        ServerPlayer player = station.getLevel().getServer() == null ? null : lookup(station.getLevel().getServer(), session.controller);
        seal(session, station instanceof ActiveStationBlockEntity active ? active : null, player, reason);
    }

    public static void sealPlayer(ServerPlayer player, String reason) {
        ActiveSession session = BY_PLAYER.get(player.getUUID());
        if (session == null) return;
        seal(session, stationOf(player.server, session), player, reason);
    }

    public static void sealAll(MinecraftServer server, String reason) {
        for (ActiveSession session : new ArrayList<>(BY_PLAYER.values())) {
            seal(session, stationOf(server, session), lookup(server, session.controller), reason);
        }
    }

    /** Ends a session without keeping its state (exact cancellation before scored work). */
    public static void discardSession(StationBlockEntity station) {
        if (station.getLevel() == null) return;
        ActiveSession session = BY_STATION.get(GlobalPos.of(station.getLevel().dimension(), station.getBlockPos()));
        if (session == null) return;
        remove(session);
        ServerPlayer player = station.getLevel().getServer() == null ? null : lookup(station.getLevel().getServer(), session.controller);
        if (player != null) {
            ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                    new SessionEndPacket(session.id, SessionEndPacket.CANCELLED, "cancel.done", null));
        }
    }

    public static void clear() {
        BY_PLAYER.clear();
        BY_STATION.clear();
        ASSIST_REQUESTS.clear();
        DETACHED.clear();
    }

    // ------------------------------------------------------------------------------------------- client intent

    public static void handleInput(ServerPlayer player, SessionInputPacket packet) {
        ActiveSession session = BY_PLAYER.get(player.getUUID());
        if (session == null || session.id != packet.sessionId()) return; // stale frames after a session ends
        long now = player.server.getTickCount();
        if (session.packetTick != now) {
            session.packetTick = now;
            session.packetsThisTick = 0;
        }
        if (++session.packetsThisTick > MAX_PACKETS_PER_TICK) {
            violation(session, player, "flood");
            return;
        }
        if (packet.sequence() <= session.lastSeq) {
            violation(session, player, "duplicate");
            return;
        }
        session.lastSeq = packet.sequence();
        byte[] bits = packet.bits();
        for (int i = 0; i < bits.length; i++) {
            if (!session.store(packet.firstStep() + i, bits[i] & 0xFF)) {
                violation(session, player, "frame");
                return;
            }
        }
    }

    public static void handleControl(ServerPlayer player, SessionControlPacket packet) {
        if (packet.action() == SessionControlPacket.ASSIST) {
            int permille = SimMath.clampAssist(packet.value() & 0xFFFF);
            ASSIST_REQUESTS.put(player.getUUID(), new int[]{permille, (packet.value() >>> 16) & 1});
            return;
        }
        ActiveSession session = BY_PLAYER.get(player.getUUID());
        if (session == null || session.id != packet.sessionId()) return;
        switch (packet.action()) {
            case SessionControlPacket.PAUSE -> {
                if (!session.paused && session.pauses < MAX_PAUSES) {
                    session.paused = true;
                    session.pauses++;
                }
            }
            case SessionControlPacket.RESUME -> {
                if (session.paused) {
                    session.paused = false;
                    session.clearInputs();
                    session.countIn = Math.max(session.countIn, session.resumeCountIn);
                    ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                            new SessionSnapshotPacket(session.id, session.sim.step(), session.sim.saveState(), false, session.buffer));
                }
            }
            case SessionControlPacket.SEAL -> seal(session, stationOf(player.server, session), player, "player");
            default -> violation(session, player, "control");
        }
    }

    private static void violation(ActiveSession session, ServerPlayer player, String kind) {
        session.violations++;
        if (session.violations > MAX_VIOLATIONS) {
            ImmersiveWool.LOGGER.warn("Immersive Wool: sealing session {} of {} after repeated protocol violations ({})", session.id, session.controllerName, kind);
            seal(session, stationOf(player.server, session), player, "protocol");
        }
    }

    private SessionManager() {}
}
