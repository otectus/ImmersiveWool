package com.otectus.immersivewool.network.packet;

import com.otectus.immersivewool.work.WorkAction;
import com.otectus.immersivewool.work.WorkCommandHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client to server: validated physical workstation gesture or focus command.
 * Never carries scores, item identities, or quality results.
 */
public record StationCommandPacket(
        BlockPos pos,
        long instanceId,
        int sequence,
        WorkAction action,
        int intArg0,
        float f0,
        float f1,
        float f2,
        float f3,
        String strArg
) {
    public static StationCommandPacket of(BlockPos pos, long instanceId, int seq, WorkAction action) {
        return new StationCommandPacket(pos, instanceId, seq, action, 0, 0f, 0f, 0f, 0f, "");
    }

    public static StationCommandPacket of(BlockPos pos, long instanceId, int seq, WorkAction action, int intArg0) {
        return new StationCommandPacket(pos, instanceId, seq, action, intArg0, 0f, 0f, 0f, 0f, "");
    }

    public static StationCommandPacket of(BlockPos pos, long instanceId, int seq, WorkAction action,
                                          int intArg0, float f0, float f1, float f2, float f3, String strArg) {
        return new StationCommandPacket(pos, instanceId, seq, action, intArg0,
                finite(f0), finite(f1), finite(f2), finite(f3), strArg == null ? "" : strArg);
    }

    private static float finite(float v) {
        return Float.isFinite(v) ? v : 0f;
    }

    public static void encode(StationCommandPacket p, FriendlyByteBuf buf) {
        buf.writeBlockPos(p.pos);
        buf.writeLong(p.instanceId);
        buf.writeVarInt(p.sequence);
        buf.writeEnum(p.action);
        buf.writeVarInt(p.intArg0);
        buf.writeFloat(finite(p.f0));
        buf.writeFloat(finite(p.f1));
        buf.writeFloat(finite(p.f2));
        buf.writeFloat(finite(p.f3));
        buf.writeUtf(p.strArg == null ? "" : p.strArg, 128);
    }

    public static StationCommandPacket decode(FriendlyByteBuf buf) {
        return new StationCommandPacket(
                buf.readBlockPos(),
                buf.readLong(),
                buf.readVarInt(),
                buf.readEnum(WorkAction.class),
                buf.readVarInt(),
                finite(buf.readFloat()),
                finite(buf.readFloat()),
                finite(buf.readFloat()),
                finite(buf.readFloat()),
                buf.readUtf(128)
        );
    }

    public static void handle(StationCommandPacket p, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer player = ctx.get().getSender();
        ctx.get().enqueueWork(() -> {
            if (player != null) {
                WorkCommandHandler.handle(player, p);
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
