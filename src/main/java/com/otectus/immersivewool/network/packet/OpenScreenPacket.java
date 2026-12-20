package com.otectus.immersivewool.network.packet;

import com.otectus.immersivewool.client.ClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server to client: open the guide or a no-cost practice session (the practice command). Nothing productive. */
public record OpenScreenPacket(int screen) {
    public static final int GUIDE = 0;
    public static final int PRACTICE_SPINNING = 1;
    public static final int PRACTICE_WEAVING = 2;

    public static void encode(OpenScreenPacket p, FriendlyByteBuf buf) {
        buf.writeByte(p.screen);
    }

    public static OpenScreenPacket decode(FriendlyByteBuf buf) {
        return new OpenScreenPacket(buf.readByte());
    }

    public static void handle(OpenScreenPacket p, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.openScreen(p)));
        ctx.get().setPacketHandled(true);
    }
}
