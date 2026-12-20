package com.otectus.immersivewool.network.packet;

import com.otectus.immersivewool.client.ClientPacketHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server to client: acknowledgment for a physical workstation command sequence. */
public record StationAckPacket(BlockPos pos, int sequence, boolean accepted, String reason) {
    public static void encode(StationAckPacket p, FriendlyByteBuf buf) {
        buf.writeBlockPos(p.pos);
        buf.writeVarInt(p.sequence);
        buf.writeBoolean(p.accepted);
        buf.writeUtf(p.reason == null ? "" : p.reason, 64);
    }

    public static StationAckPacket decode(FriendlyByteBuf buf) {
        return new StationAckPacket(buf.readBlockPos(), buf.readVarInt(), buf.readBoolean(), buf.readUtf(64));
    }

    public static void handle(StationAckPacket p, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.stationAck(p)));
        ctx.get().setPacketHandled(true);
    }
}
