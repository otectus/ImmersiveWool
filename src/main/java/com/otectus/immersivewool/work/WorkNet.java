package com.otectus.immersivewool.work;

import com.otectus.immersivewool.network.ModNetwork;
import com.otectus.immersivewool.network.packet.LoomOffersPacket;
import com.otectus.immersivewool.network.packet.OperatorPoseSyncPacket;
import com.otectus.immersivewool.network.packet.StationAckPacket;
import com.otectus.immersivewool.network.packet.StationEffectPacket;
import com.otectus.immersivewool.network.packet.StationFocusPacket;
import com.otectus.immersivewool.network.packet.StationNoticePacket;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.PacketDistributor;

import java.util.UUID;

/** Server-side helpers for workstation focus, pose, feedback, and effect packets. */
public final class WorkNet {
    private WorkNet() {}

    public static void sendFocus(ServerPlayer player, boolean enter, BlockPos pos, long instanceId, String detail) {
        if (player == null || player.connection == null) return;
        ModNetwork.CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> player),
                new StationFocusPacket(enter, pos, instanceId, detail == null ? "" : detail)
        );
    }

    public static void sendAck(ServerPlayer player, BlockPos pos, int sequence, boolean accepted, String reason) {
        if (player == null || player.connection == null) return;
        ModNetwork.CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> player),
                new StationAckPacket(pos, sequence, accepted, reason == null ? "" : reason)
        );
    }

    public static void sendNotice(ServerPlayer player, BlockPos pos, String key, String arg, boolean warning) {
        if (player == null || player.connection == null) return;
        ModNetwork.CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> player),
                new StationNoticePacket(pos, key, arg == null ? "" : arg, warning)
        );
    }

    public static void sendLoomOffers(ServerPlayer player, LoomOffersPacket packet) {
        if (player == null || player.connection == null || packet == null) return;
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }

    public static void broadcastPose(ServerLevel level, BlockPos pos, UUID operatorId,
                                     boolean active, String zone, int flags, float p0, float p1) {
        if (level == null || !level.isLoaded(pos)) return;
        ModNetwork.CHANNEL.send(
                PacketDistributor.TRACKING_CHUNK.with(() -> level.getChunkAt(pos)),
                new OperatorPoseSyncPacket(pos, operatorId, active, zone, flags, p0, p1)
        );
    }

    public static void broadcastEffect(ServerLevel level, BlockPos pos, StationEffectPacket.EffectKind kind,
                                       boolean worldCoords, int colorRgb, float x, float y, float z, int count) {
        if (level == null || !level.isLoaded(pos)) return;
        ModNetwork.CHANNEL.send(
                PacketDistributor.TRACKING_CHUNK.with(() -> level.getChunkAt(pos)),
                new StationEffectPacket(pos, kind, worldCoords, colorRgb, x, y, z, count)
        );
    }
}
