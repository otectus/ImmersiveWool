package com.otectus.immersivewool.network.packet;

import com.otectus.immersivewool.client.ClientPacketHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server to client: transient localized feedback banner at the focused station. */
public record StationNoticePacket(BlockPos pos, String key, String arg, boolean warning) {
    public static void encode(StationNoticePacket p, FriendlyByteBuf buf) {
        buf.writeBlockPos(p.pos);
        buf.writeUtf(p.key == null ? "" : p.key, 96);
        buf.writeUtf(p.arg == null ? "" : p.arg, 96);
        buf.writeBoolean(p.warning);
    }

    public static StationNoticePacket decode(FriendlyByteBuf buf) {
        return new StationNoticePacket(buf.readBlockPos(), buf.readUtf(96), buf.readUtf(96), buf.readBoolean());
    }

    public static void handle(StationNoticePacket p, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.stationNotice(p)));
        ctx.get().setPacketHandled(true);
    }
}
