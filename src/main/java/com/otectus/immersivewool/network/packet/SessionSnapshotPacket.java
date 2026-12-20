package com.otectus.immersivewool.network.packet;

import com.otectus.immersivewool.client.ClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server to client: the authoritative step and state, every five ticks and after a resume, for reconciliation. */
public record SessionSnapshotPacket(int sessionId, int step, int[] state, boolean paused, int buffer) {
    public static void encode(SessionSnapshotPacket p, FriendlyByteBuf buf) {
        buf.writeVarInt(p.sessionId);
        buf.writeVarInt(p.step);
        buf.writeVarIntArray(p.state);
        buf.writeBoolean(p.paused);
        buf.writeVarInt(p.buffer);
    }

    public static SessionSnapshotPacket decode(FriendlyByteBuf buf) {
        return new SessionSnapshotPacket(buf.readVarInt(), buf.readVarInt(), buf.readVarIntArray(64), buf.readBoolean(), buf.readVarInt());
    }

    public static void handle(SessionSnapshotPacket p, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.sessionSnapshot(p)));
        ctx.get().setPacketHandled(true);
    }
}
