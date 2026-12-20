package com.otectus.immersivewool.network.packet;

import com.otectus.immersivewool.client.ClientPacketHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server to tracking clients: spawn brief colored fiber/water particles tied to physical actions. */
public record StationEffectPacket(
        BlockPos pos,
        EffectKind kind,
        boolean worldCoords,
        int colorRgb,
        float x,
        float y,
        float z,
        int count
) {
    public enum EffectKind {
        WOOL_TUFT,
        WATER_SPLASH,
        WATER_DRIP,
        DYE_SWIRL,
        CARD_FIBER,
        SPIN_DUST,
        SHUTTLE_SPARK
    }

    private static float finite(float v) {
        return Float.isFinite(v) ? v : 0f;
    }

    public static void encode(StationEffectPacket p, FriendlyByteBuf buf) {
        buf.writeBlockPos(p.pos);
        buf.writeEnum(p.kind);
        buf.writeBoolean(p.worldCoords);
        buf.writeInt(p.colorRgb);
        buf.writeFloat(finite(p.x));
        buf.writeFloat(finite(p.y));
        buf.writeFloat(finite(p.z));
        buf.writeVarInt(Math.max(0, Math.min(32, p.count)));
    }

    public static StationEffectPacket decode(FriendlyByteBuf buf) {
        return new StationEffectPacket(
                buf.readBlockPos(),
                buf.readEnum(EffectKind.class),
                buf.readBoolean(),
                buf.readInt(),
                finite(buf.readFloat()),
                finite(buf.readFloat()),
                finite(buf.readFloat()),
                buf.readVarInt()
        );
    }

    public static void handle(StationEffectPacket p, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.stationEffect(p)));
        ctx.get().setPacketHandled(true);
    }
}
