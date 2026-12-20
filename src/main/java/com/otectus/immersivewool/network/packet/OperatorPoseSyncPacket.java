package com.otectus.immersivewool.network.packet;

import com.otectus.immersivewool.client.ClientPacketHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.UUID;
import java.util.function.Supplier;

/** Server to nearby tracking clients: mirror an operator's working arm/hand pose at a station. */
public record OperatorPoseSyncPacket(
        BlockPos pos,
        UUID operatorId,
        boolean active,
        String zone,
        int poseFlags,
        float param0,
        float param1
) {
    private static float finite(float v) {
        return Float.isFinite(v) ? v : 0f;
    }

    public static void encode(OperatorPoseSyncPacket p, FriendlyByteBuf buf) {
        buf.writeBlockPos(p.pos);
        buf.writeUUID(p.operatorId);
        buf.writeBoolean(p.active);
        buf.writeUtf(p.zone == null ? "" : p.zone, 32);
        buf.writeVarInt(p.poseFlags);
        buf.writeFloat(finite(p.param0));
        buf.writeFloat(finite(p.param1));
    }

    public static OperatorPoseSyncPacket decode(FriendlyByteBuf buf) {
        return new OperatorPoseSyncPacket(
                buf.readBlockPos(),
                buf.readUUID(),
                buf.readBoolean(),
                buf.readUtf(32),
                buf.readVarInt(),
                finite(buf.readFloat()),
                finite(buf.readFloat())
        );
    }

    public static void handle(OperatorPoseSyncPacket p, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.operatorPose(p)));
        ctx.get().setPacketHandled(true);
    }
}
