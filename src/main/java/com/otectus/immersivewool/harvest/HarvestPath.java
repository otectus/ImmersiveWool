package com.otectus.immersivewool.harvest;

import org.jetbrains.annotations.Nullable;

/** The distinct ways wool leaves a living source. Each needs its own hook; a mapping alone adds none. */
public enum HarvestPath {
    /** {@code IForgeShearable#onSheared}, called by Forge shears and Forge-aware tools. */
    FORGE_SHEAR("forge_shear"),
    /** The native {@code Shearable#shear} path: dispensers and callers of the vanilla interface. */
    NATIVE_SHEAR("native_shear"),
    /** Entity loot computed on death. */
    DEATH_LOOT("death_loot");

    private final String serializedName;

    HarvestPath(String serializedName) {
        this.serializedName = serializedName;
    }

    public String serializedName() {
        return serializedName;
    }

    @Nullable
    public static HarvestPath byName(String name) {
        for (HarvestPath path : values()) {
            if (path.serializedName.equals(name)) return path;
        }
        return null;
    }
}
