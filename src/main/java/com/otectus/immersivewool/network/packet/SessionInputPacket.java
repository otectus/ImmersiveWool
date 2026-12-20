package com.otectus.immersivewool.network.packet;

import com.otectus.immersivewool.session.SessionManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client to server: held controls for consecutive simulation steps. Intent only: never a score, a duration or an
 * item. At most {@link #MAX_FRAMES} frames; the server rejects duplicates, impossible bits, frames too far ahead and
 * floods.
 */
public record SessionInputPacket(int sessionId, int sequence, int firstStep, byte[] bits) {
    public static final int MAX_FRAMES = 8;

    public static void encode(SessionInputPacket p, FriendlyByteBuf buf) {
        buf.writeVarInt(p.sessionId);
        buf.writeVarInt(p.sequence);
        buf.writeVarInt(p.firstStep);
        buf.writeByteArray(p.bits);
    }

    public static SessionInputPacket decode(FriendlyByteBuf buf) {
        return new SessionInputPacket(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readByteArray(MAX_FRAMES));
    }

    public static void handle(SessionInputPacket p, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer player = ctx.get().getSender();
        ctx.get().enqueueWork(() -> {
            if (player != null && p.firstStep >= 0) SessionManager.handleInput(player, p);
        });
        ctx.get().setPacketHandled(true);
    }
}
