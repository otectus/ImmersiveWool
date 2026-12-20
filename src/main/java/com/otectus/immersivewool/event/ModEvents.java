package com.otectus.immersivewool.event;

import com.otectus.immersivewool.ImmersiveWool;
import com.otectus.immersivewool.config.EffectiveSettings;
import com.otectus.immersivewool.harvest.HarvestOwnership;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.server.ServerLifecycleHooks;

/** Mod-bus config events. Per-world server values are read only after they load, never baked into registration. */
public final class ModEvents {
    public static void onConfig(ModConfigEvent.Loading event) {
        if (isOurServerConfig(event.getConfig())) {
            HarvestOwnership.invalidate();
            EffectiveSettings.invalidateServer();
        }
    }

    public static void onConfigReload(ModConfigEvent.Reloading event) {
        if (!isOurServerConfig(event.getConfig())) return;
        HarvestOwnership.invalidate();
        EffectiveSettings.invalidateServer();
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) server.execute(() -> CommonEvents.afterSettingsChange(server, true));
    }

    private static boolean isOurServerConfig(ModConfig config) {
        return config.getModId().equals(ImmersiveWool.MOD_ID) && config.getType() == ModConfig.Type.SERVER;
    }

    private ModEvents() {}
}
