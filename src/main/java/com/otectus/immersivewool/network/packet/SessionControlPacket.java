package com.otectus.immersivewool.network.packet;

import com.otectus.immersivewool.session.SessionManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client to server: pause (help or settings open), resume, seal (leave), or an assistance request. */
public record SessionControlPacket(int sessionId, int action, int value) {
    public static final int PAUSE = 0;
    public static final int RESUME = 1;
    public static final int SEAL = 2;
    /** value = requested assist per-mille in the low 16 bits, relaxed-mode flag in bit 16. */
    public static final int ASSIST = 3;

    public static void encode(SessionControlPacket p, FriendlyByteBuf buf) {
        buf.writeVarInt(p.sessionId);
        buf.writeByte(p.action);
        buf.writeVarInt(p.value);
    }

    public static SessionControlPacket decode(FriendlyByteBuf buf) {
        return new SessionControlPacket(buf.readVarInt(), buf.readByte(), buf.readVarInt());
    }

    public static void handle(SessionControlPacket p, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer player = ctx.get().getSender();
        ctx.get().enqueueWork(() -> {
            if (player != null) SessionManager.handleControl(player, p);
        });
        ctx.get().setPacketHandled(true);
    }
}
