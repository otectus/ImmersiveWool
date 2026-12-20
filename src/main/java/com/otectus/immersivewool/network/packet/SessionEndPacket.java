package com.otectus.immersivewool.network.packet;

import com.otectus.immersivewool.client.ClientPacketHandler;
import com.otectus.immersivewool.session.SessionResult;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/** Server to client: the session ended (completed with its result, sealed with a reason, or cancelled). */
public record SessionEndPacket(int sessionId, int outcome, String notice, @Nullable SessionResult result) {
    public static final int COMPLETED = 0;
    public static final int SEALED = 1;
    public static final int CANCELLED = 2;

    public static void encode(SessionEndPacket p, FriendlyByteBuf buf) {
        buf.writeVarInt(p.sessionId);
        buf.writeByte(p.outcome);
        buf.writeUtf(p.notice, 64);
        buf.writeBoolean(p.result != null);
        if (p.result != null) p.result.write(buf);
    }

    public static SessionEndPacket decode(FriendlyByteBuf buf) {
        int id = buf.readVarInt();
        int outcome = buf.readByte();
        String notice = buf.readUtf(64);
        SessionResult result = buf.readBoolean() ? SessionResult.read(buf) : null;
        return new SessionEndPacket(id, outcome, notice, result);
    }

    public static void handle(SessionEndPacket p, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.sessionEnd(p)));
        ctx.get().setPacketHandled(true);
    }
}
