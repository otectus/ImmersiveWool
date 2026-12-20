package com.otectus.immersivewool.compat.extrasteps;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.config.ConfigTracker;
import net.minecraftforge.fml.config.ModConfig;

import java.util.List;
import java.util.Optional;

/**
 * The isolated Extra Steps boundary. It references no Extra Steps class: it detects the mod by id and reads one
 * boolean, {@code Processing_Chains.skipWoolProcess}, from Extra Steps' own loaded COMMON config through Forge's config
 * tracker (the key and section come from the inspected source snapshot 42c555e). It never writes that config.
 *
 * <p>No runnable Extra Steps release has been verified against this build (docs/COMPATIBILITY.md); its status is
 * reported as experimental.
 */
public final class ExtraStepsAdapter {
    public static final String MOD_ID = "extra_steps";
    private static final List<String> SKIP_WOOL_PATH = List.of("Processing_Chains", "skipWoolProcess");

    public static boolean isLoaded() {
        ModList list = ModList.get();
        return list != null && list.isLoaded(MOD_ID);
    }

    public static String version() {
        return ModList.get().getModContainerById(MOD_ID)
                .map(c -> c.getModInfo().getVersion().toString()).orElse("unknown");
    }

    /** The upstream wool switch, or empty if Extra Steps is absent, its config is not loaded or the key is missing. */
    public static Optional<Boolean> skipWoolProcess() {
        if (!isLoaded()) return Optional.empty();
        try {
            for (ModConfig config : ConfigTracker.INSTANCE.configSets().get(ModConfig.Type.COMMON)) {
                if (!MOD_ID.equals(config.getModId())) continue;
                UnmodifiableConfig data = config.getConfigData();
                if (data == null) return Optional.empty();
                Object value = data.get(SKIP_WOOL_PATH);
                return value instanceof Boolean b ? Optional.of(b) : Optional.empty();
            }
        } catch (RuntimeException e) {
            return Optional.empty();
        }
        return Optional.empty();
    }

    private ExtraStepsAdapter() {}
}
