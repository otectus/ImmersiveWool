package com.otectus.immersivewool.network.packet;

import com.otectus.immersivewool.client.ClientPacketHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server to client: enter or leave authoritative hands-on focus at a workstation. */
public record StationFocusPacket(boolean enter, BlockPos pos, long instanceId, String detail) {
    public static void encode(StationFocusPacket p, FriendlyByteBuf buf) {
        buf.writeBoolean(p.enter);
        buf.writeBlockPos(p.pos);
        buf.writeLong(p.instanceId);
        buf.writeUtf(p.detail == null ? "" : p.detail, 64);
    }

    public static StationFocusPacket decode(FriendlyByteBuf buf) {
        return new StationFocusPacket(buf.readBoolean(), buf.readBlockPos(), buf.readLong(), buf.readUtf(64));
    }

    public static void handle(StationFocusPacket p, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.stationFocus(p)));
        ctx.get().setPacketHandled(true);
    }
}
