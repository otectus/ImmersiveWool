package com.otectus.immersivewool.job;

import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/** What a job does, where it runs, and whether a player controls it. */
public enum Operation {
    WASHING(StationKind.WASH_TUB, false),
    DYEING(StationKind.WASH_TUB, false),
    DRYING(StationKind.DRYING_RACK, false),
    SPINNING(StationKind.SPINNING_WHEEL, true),
    UNRAVELING(StationKind.SPINNING_WHEEL, false),
    /** Import sorting of crumbled external wool into raw fleece with Hand Carders. */
    SORTING(StationKind.SPINNING_WHEEL, false),
    WEAVING(StationKind.WEAVERS_LOOM, true),
    /** Fixed-yield weaving (string weaving): unscored, passive, never a bonus. */
    FIXED_WEAVING(StationKind.WEAVERS_LOOM, false);

    private final StationKind station;
    private final boolean active;

    Operation(StationKind station, boolean active) {
        this.station = station;
        this.active = active;
    }

    public StationKind station() {
        return station;
    }

    /** True for the two skill interactions, which need a controlling player. */
    public boolean active() {
        return active;
    }

    public String translationKey() {
        return "operation.immersive_wool." + name().toLowerCase(Locale.ROOT);
    }

    @Nullable
    public static Operation byName(String name) {
        for (Operation op : values()) {
            if (op.name().equals(name)) return op;
        }
        return null;
    }
}
