package com.otectus.immersivewool;

import com.otectus.immersivewool.minigame.HandsOnSpinning;
import com.otectus.immersivewool.minigame.SimMath;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HandsOnSpinningTest {
    @Test
    void fullCardRollCatchDrawCompletesWithHighQuality() {
        HandsOnSpinning sim = new HandsOnSpinning(2);
        assertEquals(HandsOnSpinning.STAGE_CARDING, sim.stage());

        // Broad strokes across the 3x4 carding clumps
        for (int pass = 0; pass < 4; pass++) {
            for (int r = 0; r < 3; r++) {
                float lz = (4.8f + r * 2.35f) / 16f;
                sim.applyCardStroke(0.42f, lz, 0.7f, 0.1f);
                sim.applyCardStroke(0.66f, lz, -0.7f, 0.1f);
            }
        }
        assertEquals(HandsOnSpinning.STAGE_ROLAG_READY, sim.stage());
        assertTrue(sim.rollRolag());
        assertEquals(HandsOnSpinning.STAGE_CATCH_LEADER, sim.stage());
        assertTrue(sim.catchLeader());
        assertEquals(HandsOnSpinning.STAGE_SPINNING, sim.stage());

        for (int step = 0; step < 320 && !sim.isDone(); step++) {
            if (sim.wheelSpeed() < 520) sim.pushRim(340);
            sim.step(1, 0.50f, true, 1.0f);
        }
        assertTrue(sim.isDone());
        assertTrue(sim.finalScore() >= 9000, "Steady draw expected >= 9000, got " + sim.finalScore());
        assertEquals(1.0f, sim.bobbinFillRatio(), 0.001f);
        assertEquals(0.0f, sim.distaffFillRatio(), 0.001f);
    }

    @Test
    void slackBuildsOnExcessFeedAndRecoversWhenEased() {
        HandsOnSpinning sim = advanceToSpinning(1);
        sim.pushRim(400);
        for (int i = 0; i < 16; i++) {
            sim.step(1, 0.05f, true, 1.0f);
        }
        int peakSlack = sim.slackBow();
        assertTrue(peakSlack > 250, "Excess feed should visibly bow the thread, got " + peakSlack);

        // Ease feed into steady drafting band: wheel takes up slack cleanly
        for (int i = 0; i < 20; i++) {
            if (sim.wheelSpeed() < 450) sim.pushRim(300);
            sim.step(1, 0.50f, true, 1.0f);
        }
        assertTrue(sim.slackBow() < peakSlack / 2, "Easing feed should let wheel take up slack");
    }

    @Test
    void overdrawTriggersRecoverableSlippedEnd() {
        HandsOnSpinning sim = advanceToSpinning(1);
        sim.pushRim(450);
        int guard = 0;
        while (!sim.slippedEnd() && guard++ < 60) {
            if (sim.wheelSpeed() < 400) sim.pushRim(320);
            sim.step(1, 0.99f, true, 1.0f);
        }
        assertTrue(sim.slippedEnd(), "Extreme overdraw should slip the end instead of permanently failing");
        float woundBeforeSlip = sim.bobbinFillRatio();

        assertTrue(sim.rejoinEnd());
        assertFalse(sim.slippedEnd());
        assertTrue(sim.bobbinFillRatio() >= woundBeforeSlip);

        for (int i = 0; i < 250 && !sim.isDone(); i++) {
            if (sim.wheelSpeed() < 480) sim.pushRim(350);
            sim.step(1, 0.48f, true, 1.0f);
        }
        assertTrue(sim.isDone());
        assertTrue(sim.finalScore() >= 2000 && sim.finalScore() <= SimMath.ONE);
    }

    @Test
    void releasingHandLetsWheelCoastSafelyToRest() {
        HandsOnSpinning sim = advanceToSpinning(1);
        sim.pushRim(450);
        int startSpeed = sim.wheelSpeed();
        assertTrue(startSpeed >= 450);
        float woundBefore = sim.bobbinFillRatio();

        for (int i = 0; i < 200; i++) {
            sim.step(1, 0.05f, false, 1.0f);
        }
        assertEquals(0, sim.wheelSpeed());
        assertEquals(woundBefore, sim.bobbinFillRatio(), 0.0001f);
        assertEquals(0, sim.slackBow());
        assertEquals(0, sim.strain());
        assertFalse(sim.slippedEnd());
    }

    @Test
    void lengthWeightedQualityIsStepRateIndependent() {
        HandsOnSpinning fastTick = advanceToSpinning(2);
        for (int i = 0; i < 400 && !fastTick.isDone(); i++) {
            if (fastTick.wheelSpeed() < 520) fastTick.pushRim(350);
            fastTick.step(1, 0.48f, true, 1.0f);
        }

        HandsOnSpinning coarseTick = advanceToSpinning(2);
        for (int i = 0; i < 150 && !coarseTick.isDone(); i++) {
            if (coarseTick.wheelSpeed() < 520) coarseTick.pushRim(350);
            coarseTick.step(3, 0.48f, true, 1.0f);
        }

        assertTrue(fastTick.isDone());
        assertTrue(coarseTick.isDone());
        assertTrue(Math.abs(fastTick.finalScore() - coarseTick.finalScore()) <= 250,
                "Quality drifted across tick cadence: " + fastTick.finalScore() + " vs " + coarseTick.finalScore());
    }

    @Test
    void saveReloadRoundtripAndLegacyMigration() {
        HandsOnSpinning sim = advanceToSpinning(2);
        sim.pushRim(400);
        for (int i = 0; i < 30; i++) {
            sim.step(1, 0.48f, true, 1.0f);
        }
        int[] saved = sim.saveState();
        assertEquals(HandsOnSpinning.STATE_MAGIC, saved[0]);

        HandsOnSpinning restored = HandsOnSpinning.loadState(saved, 2);
        assertEquals(sim.stage(), restored.stage());
        assertEquals(sim.wheelSpeed(), restored.wheelSpeed());
        assertEquals(sim.bobbinFillRatio(), restored.bobbinFillRatio(), 0.0001f);
        assertEquals(sim.distaffFillRatio(), restored.distaffFillRatio(), 0.0001f);

        // Legacy v1 state array migration (no magic number)
        int[] legacySpinning = new int[]{1, 5000, 0, 0};
        HandsOnSpinning migrated = HandsOnSpinning.loadState(legacySpinning, 2);
        assertEquals(HandsOnSpinning.STAGE_SPINNING, migrated.stage());
        assertTrue(migrated.bobbinFillRatio() > 0.35f && migrated.bobbinFillRatio() < 0.55f);
    }

    private static HandsOnSpinning advanceToSpinning(int units) {
        HandsOnSpinning sim = new HandsOnSpinning(units);
        for (int pass = 0; pass < 4; pass++) {
            for (int r = 0; r < 3; r++) {
                float lz = (4.8f + r * 2.35f) / 16f;
                sim.applyCardStroke(0.42f, lz, 0.7f, 0.1f);
                sim.applyCardStroke(0.66f, lz, -0.7f, 0.1f);
            }
        }
        assertTrue(sim.rollRolag());
        assertTrue(sim.catchLeader());
        return sim;
    }
}
