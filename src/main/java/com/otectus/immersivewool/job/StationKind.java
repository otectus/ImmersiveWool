package com.otectus.immersivewool.job;

import java.util.Locale;

public enum StationKind {
    WASH_TUB,
    DRYING_RACK,
    SPINNING_WHEEL,
    WEAVERS_LOOM;

    public String translationKey() {
        return "block.immersive_wool." + name().toLowerCase(Locale.ROOT);
    }
}
