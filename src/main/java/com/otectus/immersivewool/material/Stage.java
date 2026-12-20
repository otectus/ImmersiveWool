package com.otectus.immersivewool.material;

import org.jetbrains.annotations.Nullable;

/** The four own material stages. Each has one item per vanilla dye colour: {@code <color>_<suffix>}. */
public enum Stage {
    RAW("raw", "raw_fleece"),
    WET("wet", "wet_fleece"),
    CLEAN("clean", "clean_fleece"),
    YARN("yarn", "yarn");

    private final String serializedName;
    private final String suffix;

    Stage(String serializedName, String suffix) {
        this.serializedName = serializedName;
        this.suffix = suffix;
    }

    public String serializedName() {
        return serializedName;
    }

    /** Registry path suffix, e.g. {@code raw_fleece}. */
    public String suffix() {
        return suffix;
    }

    public String translationKey() {
        return "stage.immersive_wool." + serializedName;
    }

    @Nullable
    public static Stage byName(String name) {
        for (Stage stage : values()) {
            if (stage.serializedName.equals(name)) return stage;
        }
        return null;
    }
}
