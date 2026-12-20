package com.otectus.immersivewool.minigame;

/**
 * A pure, deterministic skill simulation advanced in fixed 50 ms steps. The server owns the authoritative instance;
 * the client runs an identical one for prediction. No Minecraft classes, no wall clock, no floating point.
 */
public interface TextileSimulation {
    /** Steps simulated so far. */
    int step();

    /** Advances one step with the controls held during it ({@link InputBits}). Ignored once finished. */
    void advance(int inputBits);

    boolean finished();

    /** True once a scored phase has begun; before that, an explicit Cancel may refund the job exactly. */
    boolean scoredWorkStarted();

    /** The score so far (0..100); final once {@link #finished()}. */
    int score();

    /** Valid input bits for this simulation; anything else in a frame is a protocol violation. */
    int inputMask();

    /** Complete mutable state, for sealing, recovery and client reconciliation. */
    int[] saveState();

    void loadState(int[] state);
}
