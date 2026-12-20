package com.otectus.immersivewool.minigame;

/**
 * One input frame per simulation step: the set of controls held during that step. Clients send held state, never
 * presses; the simulations derive fresh presses themselves, so holding a key is never a series of presses and a
 * repeated packet can not score twice.
 */
public final class InputBits {
    public static final int NONE = 0;

    // Spinning wheel
    public static final int CARD = 1;
    public static final int FEED = 2;
    public static final int SPINNING_MASK = CARD | FEED;

    // Weaver's loom
    public static final int SHUTTLE_LEFT = 1;
    public static final int SHUTTLE_RIGHT = 2;
    public static final int PACK = 4;
    /** Reduced-input mode: one action that performs whichever action the loom currently shows. */
    public static final int WORK = 8;
    public static final int WEAVING_MASK = SHUTTLE_LEFT | SHUTTLE_RIGHT | PACK | WORK;

    private InputBits() {}
}
