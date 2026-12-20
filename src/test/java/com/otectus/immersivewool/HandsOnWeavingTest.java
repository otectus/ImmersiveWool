package com.otectus.immersivewool;

import com.otectus.immersivewool.minigame.HandsOnWeaving;
import com.otectus.immersivewool.minigame.SimMath;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HandsOnWeavingTest {
    @Test
    void tabbyLinkedShedCompletesSmoothly() {
        HandsOnWeaving sim = new HandsOnWeaving(HandsOnWeaving.WeaveStyle.TABBY, 2, 9500);
        assertTrue(sim.seatSpools(false));
        assertEquals(HandsOnWeaving.STAGE_DRESS_WARP, sim.stage());
        assertTrue(sim.dressWarp(1.0f));
        assertEquals(HandsOnWeaving.STAGE_WEAVING, sim.stage());
        assertTrue(sim.shedOpen());

        for (int row = 0; row < sim.totalRows(); row++) {
            assertTrue(sim.shedOpen(), "Tabby should auto-link shed open on row " + row);
            assertTrue(sim.throwShuttleAcross());
            assertFalse(sim.hasShortPassGap());
            assertTrue(sim.pullBeater(1.0f));
        }

        assertEquals(HandsOnWeaving.STAGE_ROLL_UP, sim.stage());
        assertTrue(sim.rollCloth());
        assertTrue(sim.isDone());
        assertTrue(sim.finalScore() >= 9000);
    }

    @Test
    void shortPassGapDetectedAndRecoverableBeforePacking() {
        HandsOnWeaving sim = new HandsOnWeaving(HandsOnWeaving.WeaveStyle.TABBY, 1, 7000);
        sim.seatSpools(false);
        sim.dressWarp(1.0f);

        // Slide only partway across (leaves right edge gap)
        assertTrue(sim.moveShuttle(0.45f, true));
        assertTrue(sim.hasShortPassGap(), "Stopping shuttle at 45% must leave a short pass gap");
        assertFalse(sim.pullBeater(1.0f), "Large short gap should pause beater & allow player recovery");
        assertEquals(0, sim.packedRows());

        // Draw across cleanly to full opposite edge
        assertTrue(sim.moveShuttle(1.0f, true));
        assertFalse(sim.hasShortPassGap());
        assertTrue(sim.pullBeater(1.0f));
        assertEquals(1, sim.packedRows());
    }

    @Test
    void twillDeliberateShedAndAccentSwapPauseRepeat() {
        HandsOnWeaving sim = new HandsOnWeaving(HandsOnWeaving.WeaveStyle.TWILL, 2, 8500);
        sim.seatSpools(true);
        sim.dressWarp(1.0f);

        // Row 0 manual
        assertTrue(sim.throwShuttleAcross());
        assertTrue(sim.pullBeater(1.0f));
        assertFalse(sim.shedOpen(), "Twill requires deliberate shed toggle on next row");
        assertTrue(sim.toggleShed());
        assertTrue(sim.shedOpen());

        // Enable Repeat after row 0
        assertTrue(sim.setRepeat(true));
        int guard = 0;
        while (sim.repeatActive() && !sim.needsAccentSwap() && guard++ < 120) {
            sim.stepRepeat(2);
        }
        assertTrue(sim.needsAccentSwap(), "Accent swap row in Twill must pause Repeat cleanly");
        assertFalse(sim.repeatActive());

        // Swap shuttle cleanly & finish
        sim.swapShuttle();
        assertFalse(sim.needsAccentSwap());
        while (sim.stage() == HandsOnWeaving.STAGE_WEAVING && guard++ < 250) {
            if (!sim.shedOpen()) sim.toggleShed();
            sim.throwShuttleAcross();
            sim.pullBeater(1.0f);
            if (sim.needsAccentSwap()) sim.swapShuttle();
        }
        assertEquals(HandsOnWeaving.STAGE_ROLL_UP, sim.stage());
        assertTrue(sim.rollCloth());
        assertTrue(sim.isDone());
    }

    @Test
    void higherYarnQualityImprovesGraceAndScore() {
        HandsOnWeaving rough = new HandsOnWeaving(HandsOnWeaving.WeaveStyle.TABBY, 1, 2500);
        HandsOnWeaving master = new HandsOnWeaving(HandsOnWeaving.WeaveStyle.TABBY, 1, SimMath.ONE);

        for (HandsOnWeaving sim : new HandsOnWeaving[]{rough, master}) {
            sim.seatSpools(false);
            sim.dressWarp(1.0f);
            for (int r = 0; r < sim.totalRows(); r++) {
                sim.throwShuttleAcross();
                sim.pullBeater(1.0f);
            }
            sim.rollCloth();
        }
        assertTrue(rough.isDone() && master.isDone());
        assertTrue(rough.finalScore() >= 2500, "Rough batch still yields valid useful textile");
        assertTrue(master.finalScore() > rough.finalScore(), "Careful yarn makes weaving outcome stronger");
    }

    @Test
    void saveReloadRoundtripAndLegacyMigration() {
        HandsOnWeaving sim = new HandsOnWeaving(HandsOnWeaving.WeaveStyle.HERRINGBONE, 3, 8800);
        sim.seatSpools(true);
        sim.dressWarp(1.0f);
        sim.throwShuttleAcross();
        sim.pullBeater(1.0f);
        sim.toggleShed();
        sim.moveShuttle(0.62f, false);

        int[] saved = sim.saveState();
        assertEquals(HandsOnWeaving.STATE_MAGIC, saved[0]);

        HandsOnWeaving restored = HandsOnWeaving.loadState(saved, HandsOnWeaving.WeaveStyle.TABBY, 1, 5000);
        assertEquals(HandsOnWeaving.WeaveStyle.HERRINGBONE, restored.style());
        assertEquals(1, restored.packedRows());
        assertTrue(restored.rowHasLooseWeft());
        assertEquals(0.62f, restored.shuttleNorm(), 0.01f);

        // Legacy v1 array migration
        HandsOnWeaving migrated = HandsOnWeaving.loadState(new int[]{2, 0, 100}, HandsOnWeaving.WeaveStyle.TABBY, 2, 7000);
        assertEquals(HandsOnWeaving.STAGE_WEAVING, migrated.stage());
        assertEquals(2, migrated.packedRows());
    }
}
