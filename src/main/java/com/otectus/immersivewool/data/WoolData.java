package com.otectus.immersivewool.data;

import com.otectus.immersivewool.ImmersiveWool;
import com.otectus.immersivewool.minigame.SpinningParams;
import com.otectus.immersivewool.minigame.WeavingParams;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * One immutable generation of the non-recipe datapack definitions. A reload builds a fresh instance and publishes it
 * only if it is globally valid; otherwise the previous generation stays in force. Jobs never read this after they
 * start: they snapshot the profile values they use.
 */
public record WoolData(int generation, Map<ResourceLocation, SpinningParams> spinningProfiles,
                       Map<ResourceLocation, WeavingParams> weavingProfiles, List<FiberSource> fiberSources,
                       List<ImportMapping> importMappings, List<String> problems) {
    public static final ResourceLocation DEFAULT_SPINNING = ImmersiveWool.id("default_spinning");
    public static final ResourceLocation DEFAULT_WEAVING = ImmersiveWool.id("default_weaving");

    /** Built-in fallback before any datapack has loaded: default profiles, no sources, no imports. */
    public static final WoolData BUILTIN = new WoolData(0, Map.of(DEFAULT_SPINNING, SpinningParams.DEFAULT),
            Map.of(DEFAULT_WEAVING, WeavingParams.DEFAULT), List.of(), List.of(), List.of());

    private static volatile WoolData server = BUILTIN;
    private static volatile WoolData client = BUILTIN;

    public static WoolData server() {
        return server;
    }

    public static WoolData client() {
        return client;
    }

    public static WoolData of(boolean clientSide) {
        return clientSide ? client : server;
    }

    static void publishServer(WoolData data) {
        server = data;
    }

    public static void publishClient(WoolData data) {
        client = data;
    }

    @Nullable
    public SpinningParams spinningProfile(ResourceLocation id) {
        return spinningProfiles.get(id);
    }

    @Nullable
    public WeavingParams weavingProfile(ResourceLocation id) {
        return weavingProfiles.get(id);
    }

    /**
     * The source that applies to an entity type: explicit exclusion first (checked by the caller), then the highest
     * priority, then the lowest resource id (a tie is logged once at load).
     */
    @Nullable
    public FiberSource sourceFor(EntityType<?> type) {
        FiberSource best = null;
        for (FiberSource source : fiberSources) {
            if (!source.matches(type)) continue;
            if (best == null || source.priority() > best.priority()
                    || (source.priority() == best.priority() && source.id().compareTo(best.id()) < 0)) {
                best = source;
            }
        }
        return best;
    }

    static final Comparator<FiberSource> PRECEDENCE = Comparator.comparingInt(FiberSource::priority).reversed()
            .thenComparing(FiberSource::id);
}
