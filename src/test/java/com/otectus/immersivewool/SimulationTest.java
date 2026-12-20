package com.otectus.immersivewool;

import com.otectus.immersivewool.minigame.DryingMath;
import com.otectus.immersivewool.minigame.InputBits;
import com.otectus.immersivewool.minigame.SimMath;
import com.otectus.immersivewool.minigame.SpinningParams;
import com.otectus.immersivewool.minigame.SpinningSimulation;
import com.otectus.immersivewool.minigame.WeavingParams;
import com.otectus.immersivewool.minigame.WeavingSimulation;
import com.otectus.immersivewool.testshared.ReferencePlayers;
import org.junit.jupiter.api.Test;

import java.util.function.ToIntFunction;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SimulationTest {
    private static int spin(long seed, int assist, ToIntFunction<SpinningSimulation> player) {
        SpinningSimulation sim = new SpinningSimulation(SpinningParams.DEFAULT, seed, assist);
        int guard = 0;
        while (!sim.finished() && guard++ < 10_000) sim.advance(player.applyAsInt(sim));
        assertTrue(sim.finished());
        return sim.score();
    }

    private static int weave(long seed, int assist, ToIntFunction<WeavingSimulation> player) {
        WeavingSimulation sim = new WeavingSimulation(WeavingParams.DEFAULT, seed, assist);
        while (!sim.finished()) sim.advance(player.applyAsInt(sim));
        return sim.score();
    }

    @Test
    void defaultsMatchTheSpecifiedDurations() {
        // 2 s count-in + 4 s carding + 12 s spinning = 18 s; weaving 2 s + 6 x 2 s + 2 s = 16 s.
        assertEquals(18, SpinningParams.DEFAULT.nominalSeconds());
        assertEquals(16, WeavingParams.DEFAULT.nominalSeconds());
        SpinningParams.DEFAULT.validate();
        WeavingParams.DEFAULT.validate();
    }

    @Test
    void carefulSpinningIsMasterworkAndIdleSpinningIsCrude() {
        for (long seed = 1; seed <= 40; seed++) {
            int careful = spin(seed, SimMath.ASSIST_NONE, ReferencePlayers::carefulSpinner);
            assertTrue(careful >= 90, "seed " + seed + " careful " + careful);
            int idle = spin(seed, SimMath.ASSIST_NONE, ReferencePlayers::idleSpinner);
            assertTrue(idle < 35, "seed " + seed + " idle " + idle);
            int over = spin(seed, SimMath.ASSIST_NONE, ReferencePlayers::overFeedingSpinner);
            assertTrue(over < 35, "seed " + seed + " over-feeding " + over);
        }
    }

    @Test
    void spinningScoresAreGradedByAccuracy() {
        int near = spin(7, SimMath.ASSIST_NONE, s -> ReferencePlayers.offsetSpinner(s, 1000));
        int far = spin(7, SimMath.ASSIST_NONE, s -> ReferencePlayers.offsetSpinner(s, 2600));
        assertEquals(100, near, "inside the band is full credit");
        assertTrue(far < near && far > 0, "outside the band falls off linearly: " + far);
    }

    @Test
    void spinningStartsCentredAndDriftStaysBounded() {
        SpinningSimulation sim = new SpinningSimulation(SpinningParams.DEFAULT, 99, SimMath.ASSIST_NONE);
        assertEquals(SimMath.ONE / 2, sim.tension());
        assertEquals(SimMath.ONE / 2, sim.center(0));
        int previous = sim.center(0);
        for (int step = 0; step < SpinningParams.DEFAULT.spinTicks(); step++) {
            int c = sim.center(step);
            assertTrue(Math.abs(c - SimMath.ONE / 2) <= SpinningParams.DEFAULT.driftAmplitude());
            assertTrue(Math.abs(c - previous) <= 2 * SpinningParams.DEFAULT.driftAmplitude() * 3 / 2 / SpinningParams.DEFAULT.driftWaypointTicks() + 1,
                    "drift is slow and has no jumps");
            previous = c;
        }
    }

    @Test
    void cardingCountsOnlyActualWork() {
        SpinningSimulation sim = new SpinningSimulation(SpinningParams.DEFAULT, 3, SimMath.ASSIST_NONE);
        for (int i = 0; i < 500; i++) sim.advance(InputBits.NONE);
        assertEquals(SpinningSimulation.PHASE_CARDING, sim.phase(), "waits at the transition for the player");
        assertFalse(sim.scoredWorkStarted());
        for (int i = 0; i < SpinningParams.DEFAULT.cardingWork(); i++) sim.advance(InputBits.CARD);
        assertEquals(SpinningSimulation.PHASE_SPINNING, sim.phase());
        assertTrue(sim.scoredWorkStarted());
    }

    @Test
    void simulationsAreDeterministicAndResumeExactly() {
        SpinningSimulation a = new SpinningSimulation(SpinningParams.DEFAULT, 12345, 1200);
        SpinningSimulation b = new SpinningSimulation(SpinningParams.DEFAULT, 12345, 1200);
        for (int i = 0; i < 150; i++) {
            int bits = ReferencePlayers.offsetSpinner(a, (i % 7) * 300);
            a.advance(bits);
            b.advance(bits);
        }
        assertArrayEquals(a.saveState(), b.saveState());
        // Seal and resume: a fresh instance with the same seed continues identically.
        SpinningSimulation resumed = new SpinningSimulation(SpinningParams.DEFAULT, 12345, 1200);
        resumed.loadState(a.saveState());
        while (!a.finished()) {
            int bits = ReferencePlayers.carefulSpinner(a);
            a.advance(bits);
            resumed.advance(bits);
        }
        assertEquals(a.score(), resumed.score());
        assertArrayEquals(a.saveState(), resumed.saveState());
        assertThrows(IllegalArgumentException.class, () -> resumed.loadState(new int[]{1, 2, 3}));
    }

    @Test
    void perfectWeavingScoresOneHundredInBothInputModes() {
        for (long seed = 1; seed <= 40; seed++) {
            assertEquals(100, weave(seed, SimMath.ASSIST_NONE, ReferencePlayers::perfectWeaver), "two-key, seed " + seed);
            assertEquals(100, weave(seed, SimMath.ASSIST_NONE, ReferencePlayers::singleActionWeaver), "single action, seed " + seed);
            assertEquals(100, weave(seed, 1500, ReferencePlayers::perfectWeaver), "assisted keeps the full score");
        }
    }

    @Test
    void lateAndWrongActionsCostCreditButNeverMoreThanOnce() {
        int late = weave(5, SimMath.ASSIST_NONE, s -> ReferencePlayers.weaverWithDelay(s, 6));
        assertTrue(late < 100 && late > 0, "late " + late);
        int wrong = weave(5, SimMath.ASSIST_NONE, ReferencePlayers::wrongSideWeaver);
        assertEquals(50, wrong, "wrong side scores zero for the shuttle only; packing still counts");
        int idle = weave(5, SimMath.ASSIST_NONE, s -> InputBits.NONE);
        assertEquals(0, idle);
        int mash = weave(5, SimMath.ASSIST_NONE, ReferencePlayers::masher);
        assertEquals(0, mash, "a held key is one press, made before any window opens");
    }

    @Test
    void assistanceWidensWindowsSoLatePressesEarnMore() {
        int plain = weave(9, SimMath.ASSIST_NONE, s -> ReferencePlayers.weaverWithDelay(s, 6));
        int assisted = weave(9, 1500, s -> ReferencePlayers.weaverWithDelay(s, 6));
        assertTrue(assisted >= plain, "assisted " + assisted + " plain " + plain);
    }

    @Test
    void repeatedPressesInOneWindowScoreOnce() {
        WeavingSimulation sim = new WeavingSimulation(WeavingParams.DEFAULT, 77, SimMath.ASSIST_NONE);
        int side = sim.expectedSide(0) == WeavingSimulation.LEFT ? InputBits.SHUTTLE_LEFT : InputBits.SHUTTLE_RIGHT;
        while (sim.tickInRow(sim.step()) < sim.shuttleOpen(0)) sim.advance(InputBits.NONE);
        sim.advance(side); // early press resolves the shuttle
        int first = sim.shuttleCredit(0);
        sim.advance(InputBits.NONE);
        while (sim.tickInRow(sim.step()) < sim.shuttleIdeal(0)) sim.advance(InputBits.NONE);
        sim.advance(side); // a later perfect press can not replace it
        assertEquals(first, sim.shuttleCredit(0));
        assertTrue(first < SimMath.ONE);
    }

    @Test
    void missedShuttleLeavesALooseRowButPackingContinues() {
        WeavingSimulation sim = new WeavingSimulation(WeavingParams.DEFAULT, 4, SimMath.ASSIST_NONE);
        while (sim.rowAt(sim.step()) == 0) {
            int t = sim.tickInRow(sim.step());
            sim.advance(t == sim.packIdeal(0) ? InputBits.PACK : InputBits.NONE);
        }
        assertTrue(sim.looseRow(0));
        assertEquals(SimMath.ONE, sim.packCredit(0));
        assertEquals(SimMath.ONE / 2, sim.rowScore(0));
    }

    @Test
    void weavingStateRoundTrips() {
        WeavingSimulation sim = new WeavingSimulation(WeavingParams.DEFAULT, 31337, 1100);
        for (int i = 0; i < 97; i++) sim.advance(ReferencePlayers.perfectWeaver(sim));
        WeavingSimulation copy = sim.copy();
        while (!sim.finished()) {
            int bits = ReferencePlayers.perfectWeaver(sim);
            sim.advance(bits);
            copy.advance(bits);
        }
        assertEquals(sim.score(), copy.score());
        assertThrows(IllegalArgumentException.class, () -> copy.loadState(new int[]{0, 0}));
    }

    @Test
    void dryingRatesAreClampedAndIndoorNightAlwaysProgresses() {
        assertEquals(0, DryingMath.rate(true, false, false), "rain pauses");
        assertEquals(1000, DryingMath.rate(false, false, false), "sheltered or night");
        assertEquals(1250, DryingMath.rate(false, true, false), "sunlit");
        assertEquals(750, DryingMath.rate(false, false, true), "cold");
        assertEquals(1000, DryingMath.rate(false, true, true), "sunlit and cold");
        assertTrue(DryingMath.rate(false, false, true) >= DryingMath.MIN_RATE);
        // 600 work ticks at 1.0 need exactly 600 loaded ticks; at 1.25, 480.
        long required = DryingMath.requiredMilliWork(600);
        assertEquals(required, DryingMath.earned(600, 1000));
        assertEquals(required, DryingMath.earned(480, 1250));
        assertEquals(SimMath.ONE / 2, DryingMath.progress(DryingMath.earned(300, 1000), required));
        assertEquals(1, DryingMath.effectiveTicks(0, 1.0));
        assertEquals(1200, DryingMath.effectiveTicks(600, 2.0));
        assertEquals(600, DryingMath.effectiveTicks(600, Double.NaN));
    }
}
