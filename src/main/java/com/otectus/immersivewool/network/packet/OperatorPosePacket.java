package com.otectus.immersivewool.network.packet;

import com.otectus.immersivewool.work.StationLeases;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client to server: operator's focused working hand pose for observer visibility. */
public record OperatorPosePacket(
        BlockPos pos,
        long instanceId,
        String zone,
        int poseFlags,
        float param0,
        float param1
) {
    private static float finite(float v) {
        return Float.isFinite(v) ? v : 0f;
    }

    public static void encode(OperatorPosePacket p, FriendlyByteBuf buf) {
        buf.writeBlockPos(p.pos);
        buf.writeLong(p.instanceId);
        buf.writeUtf(p.zone == null ? "" : p.zone, 32);
        buf.writeVarInt(p.poseFlags);
        buf.writeFloat(finite(p.param0));
        buf.writeFloat(finite(p.param1));
    }

    public static OperatorPosePacket decode(FriendlyByteBuf buf) {
        return new OperatorPosePacket(
                buf.readBlockPos(),
                buf.readLong(),
                buf.readUtf(32),
                buf.readVarInt(),
                finite(buf.readFloat()),
                finite(buf.readFloat())
        );
    }

    public static void handle(OperatorPosePacket p, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer player = ctx.get().getSender();
        ctx.get().enqueueWork(() -> {
            if (player != null) {
                StationLeases.updatePose(player, p);
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
