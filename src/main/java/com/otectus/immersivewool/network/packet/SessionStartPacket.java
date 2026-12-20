package com.otectus.immersivewool.network.packet;

import com.otectus.immersivewool.client.ClientPacketHandler;
import com.otectus.immersivewool.job.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server to client: full session state at start or resume (seed, snapshotted parameters, simulation state). */
public record SessionStartPacket(BlockPos pos, int sessionId, Operation operation, long seed, int[] params, int[] state,
                                 int assist, int countIn, boolean resumed, boolean shared) {
    public static void encode(SessionStartPacket p, FriendlyByteBuf buf) {
        buf.writeBlockPos(p.pos);
        buf.writeVarInt(p.sessionId);
        buf.writeEnum(p.operation);
        buf.writeLong(p.seed);
        buf.writeVarIntArray(p.params);
        buf.writeVarIntArray(p.state);
        buf.writeVarInt(p.assist);
        buf.writeVarInt(p.countIn);
        buf.writeBoolean(p.resumed);
        buf.writeBoolean(p.shared);
    }

    public static SessionStartPacket decode(FriendlyByteBuf buf) {
        return new SessionStartPacket(buf.readBlockPos(), buf.readVarInt(), buf.readEnum(Operation.class), buf.readLong(),
                buf.readVarIntArray(64), buf.readVarIntArray(64), buf.readVarInt(), buf.readVarInt(), buf.readBoolean(), buf.readBoolean());
    }

    public static void handle(SessionStartPacket p, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.sessionStart(p)));
        ctx.get().setPacketHandled(true);
    }
}
