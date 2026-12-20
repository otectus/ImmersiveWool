package com.otectus.immersivewool.testshared;

import com.otectus.immersivewool.minigame.InputBits;
import com.otectus.immersivewool.minigame.SpinningSimulation;
import com.otectus.immersivewool.minigame.WeavingSimulation;

/**
 * Reference players for both skill interactions: each returns the input frame a player of a given style would send
 * for the next step. Shared by the unit tests and the GameTests, never shipped.
 */
public final class ReferencePlayers {
    /** Cards continuously, then keeps the strand on the band centre by feeding whenever it is slack. */
    public static int carefulSpinner(SpinningSimulation sim) {
        if (sim.phase() == SpinningSimulation.PHASE_CARDING) return InputBits.CARD;
        return sim.tension() < sim.center(sim.spinStep()) ? InputBits.FEED : InputBits.NONE;
    }

    /** Cards, then never feeds: the strand goes slack and stays there. */
    public static int idleSpinner(SpinningSimulation sim) {
        return sim.phase() == SpinningSimulation.PHASE_CARDING ? InputBits.CARD : InputBits.NONE;
    }

    /** Cards, then holds Feed throughout: the strand is over-tensioned. */
    public static int overFeedingSpinner(SpinningSimulation sim) {
        return sim.phase() == SpinningSimulation.PHASE_CARDING ? InputBits.CARD : InputBits.FEED;
    }

    /** Aims a fixed offset above the centre (positive) or below it (negative), for intermediate scores. */
    public static int offsetSpinner(SpinningSimulation sim, int offset) {
        if (sim.phase() == SpinningSimulation.PHASE_CARDING) return InputBits.CARD;
        return sim.tension() < sim.center(sim.spinStep()) + offset ? InputBits.FEED : InputBits.NONE;
    }

    /** Presses the shown shuttle side and Pack exactly on each row's ideal tick, releasing in between. */
    public static int perfectWeaver(WeavingSimulation sim) {
        return weaverWithDelay(sim, 0);
    }

    /** Like {@link #perfectWeaver} but every press lands {@code delay} ticks late. */
    public static int weaverWithDelay(WeavingSimulation sim, int delay) {
        int step = sim.step();
        if (step >= sim.params().scoredTicks()) return InputBits.NONE;
        int row = sim.rowAt(step);
        int t = sim.tickInRow(step);
        int bits = InputBits.NONE;
        if (t == sim.shuttleIdeal(row) + delay) {
            bits |= sim.expectedSide(row) == WeavingSimulation.LEFT ? InputBits.SHUTTLE_LEFT : InputBits.SHUTTLE_RIGHT;
        }
        if (t == sim.packIdeal(row) + delay) bits |= InputBits.PACK;
        return bits;
    }

    /** The reduced-input player: one Work action on each ideal tick. */
    public static int singleActionWeaver(WeavingSimulation sim) {
        int step = sim.step();
        if (step >= sim.params().scoredTicks()) return InputBits.NONE;
        int row = sim.rowAt(step);
        int t = sim.tickInRow(step);
        return t == sim.shuttleIdeal(row) || t == sim.packIdeal(row) ? InputBits.WORK : InputBits.NONE;
    }

    /** Always sends the shuttle from the wrong side, but packs on time. */
    public static int wrongSideWeaver(WeavingSimulation sim) {
        int step = sim.step();
        if (step >= sim.params().scoredTicks()) return InputBits.NONE;
        int row = sim.rowAt(step);
        int t = sim.tickInRow(step);
        int bits = InputBits.NONE;
        if (t == sim.shuttleIdeal(row)) {
            bits |= sim.expectedSide(row) == WeavingSimulation.LEFT ? InputBits.SHUTTLE_RIGHT : InputBits.SHUTTLE_LEFT;
        }
        if (t == sim.packIdeal(row)) bits |= InputBits.PACK;
        return bits;
    }

    /** Holds every key down for the whole session. */
    public static int masher(WeavingSimulation sim) {
        return InputBits.SHUTTLE_LEFT | InputBits.SHUTTLE_RIGHT | InputBits.PACK;
    }

    private ReferencePlayers() {}
}
