package com.otectus.immersivewool.station;

/**
 * Fixed station inventory layouts (constants for 0.1.0: changing them changes the serialised layout). The exposed
 * automation slots per face are documented in docs/ARCHITECTURE.md, "Automation faces".
 */
public final class Slots {
    public static final int TUB_INPUT = 0;
    public static final int TUB_DYE = 1;
    public static final int TUB_OUT_A = 2;
    public static final int TUB_OUT_B = 3;
    public static final int TUB_SIZE = 4;
    public static final int[] TUB_OUTPUTS = {TUB_OUT_A, TUB_OUT_B};
    public static final int TUB_CAPACITY_MB = 4000;

    public static final int RACK_LANES = 4;
    public static final int RACK_LANE_CAPACITY = 16;

    public static final int WHEEL_INPUT = 0;
    public static final int WHEEL_TOOL = 1;
    public static final int WHEEL_OUT_A = 2;
    public static final int WHEEL_OUT_B = 3;
    public static final int WHEEL_SIZE = 4;
    public static final int[] WHEEL_OUTPUTS = {WHEEL_OUT_A, WHEEL_OUT_B};

    public static final int LOOM_INPUT_FIRST = 0;
    public static final int LOOM_INPUTS = 4;
    public static final int LOOM_TOOL = 4;
    public static final int LOOM_OUT_A = 5;
    public static final int LOOM_OUT_B = 6;
    public static final int LOOM_SIZE = 7;
    public static final int[] LOOM_OUTPUTS = {LOOM_OUT_A, LOOM_OUT_B};

    /** Sorting of crumbled external wool: a short passive job (2 s). */
    public static final int SORTING_TICKS = 40;

    private Slots() {}
}
