package com.otectus.immersivewool.network.packet;

import com.otectus.immersivewool.client.ClientPacketHandler;
import com.otectus.immersivewool.config.EffectiveSettings;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server to client: the effective gameplay settings and source-owner resolution, at login and after reloads. */
public record SyncSettingsPacket(EffectiveSettings settings) {
    public static void encode(SyncSettingsPacket p, FriendlyByteBuf buf) {
        p.settings.write(buf);
    }

    public static SyncSettingsPacket decode(FriendlyByteBuf buf) {
        return new SyncSettingsPacket(EffectiveSettings.read(buf));
    }

    public static void handle(SyncSettingsPacket p, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.settings(p)));
        ctx.get().setPacketHandled(true);
    }
}
