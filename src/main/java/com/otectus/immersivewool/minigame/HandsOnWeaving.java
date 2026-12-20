package com.otectus.immersivewool.minigame;

/**
 * Pure-Java deterministic hands-on Weaver's Loom simulation.
 * Models pattern choice, spool seating, single-sweep warp dressing, shed opening,
 * shuttle passes with recoverable short-pass gaps, accent shuttle swaps,
 * beater packing, Repeat flow, and cloth beam roll-up.
 */
public final class HandsOnWeaving {
    public static final int STATE_MAGIC = -202;

    public static final int STAGE_SEAT_SPOOLS = 0;
    public static final int STAGE_DRESS_WARP = 1;
    public static final int STAGE_WEAVING = 2;
    public static final int STAGE_ROLL_UP = 3;
    public static final int STAGE_DONE = 4;

    public static final int MAX_TRACKED_ROWS = 12;

    public enum WeaveStyle {
        TABBY(4, true),
        TWILL(5, false),
        HERRINGBONE(6, false);

        public final int baseRows;
        public final boolean autoLinkedShed;

        WeaveStyle(int baseRows, boolean autoLinkedShed) {
            this.baseRows = baseRows;
            this.autoLinkedShed = autoLinkedShed;
        }

        public static WeaveStyle byOrdinal(int ord) {
            WeaveStyle[] vals = values();
            return ord >= 0 && ord < vals.length ? vals[ord] : TABBY;
        }
    }

    private WeaveStyle style = WeaveStyle.TABBY;
    private int stage = STAGE_SEAT_SPOOLS;
    private int units = 1;
    private int yarnScore = 7000;

    private boolean mainSpoolSeated;
    private boolean accentSpoolSeated;
    private int warpTension;        // 0..1000
    private int totalRows = 4;
    private int packedRows;

    private boolean shedOpen;
    private int shedParity;         // 0..3
    private int shuttlePos;         // 0=left .. 1000=right
    private int passStartSide;      // 0=started left->right, 1=started right->left
    private int rowMinReach = 1000; // 0..1000 min X reached by shuttle on current loose row
    private int rowMaxReach;        // 0..1000 max X reached by shuttle on current loose row
    private boolean rowHasLooseWeft;
    private boolean usingAccentShuttle;
    private boolean needsAccentSwap;
    private boolean repeatActive;
    private int beaterPull;         // 0..1000
    private int repeatPhaseTick;

    private final int[] rowColors = new int[MAX_TRACKED_ROWS]; // 0=main, 1=accent
    private long qualitySum;
    private int qualityCount;

    public HandsOnWeaving(WeaveStyle style, int units, int yarnScore) {
        this.style = style == null ? WeaveStyle.TABBY : style;
        this.units = Math.max(1, units);
        this.yarnScore = Math.max(1000, Math.min(SimMath.ONE, yarnScore));
        this.totalRows = Math.min(MAX_TRACKED_ROWS, this.style.baseRows + Math.min(2, this.units / 3));
    }

    public void setStyle(WeaveStyle next) {
        if (next == null || stage >= STAGE_WEAVING) return;
        this.style = next;
        this.totalRows = Math.min(MAX_TRACKED_ROWS, next.baseRows + Math.min(2, this.units / 3));
    }

    public boolean seatSpools(boolean hasAccent) {
        mainSpoolSeated = true;
        accentSpoolSeated = hasAccent;
        if (stage == STAGE_SEAT_SPOOLS) {
            stage = STAGE_DRESS_WARP;
        }
        return true;
    }

    public boolean dressWarp(float amount) {
        if (stage == STAGE_SEAT_SPOOLS) {
            seatSpools(accentSpoolSeated);
        }
        if (stage != STAGE_DRESS_WARP) return false;
        int add = Math.max(150, Math.round(Math.max(0.2f, Math.min(1.5f, amount)) * 1000f));
        warpTension = Math.min(1000, warpTension + add);
        if (warpTension >= 1000) {
            stage = STAGE_WEAVING;
            shedOpen = true;
            shedParity = 0;
            shuttlePos = 0;
            passStartSide = 0;
            resetRowPassTracking();
            return true;
        }
        return true;
    }

    public boolean toggleShed() {
        if (stage != STAGE_WEAVING) return false;
        shedOpen = !shedOpen;
        if (shedOpen) {
            shedParity = (packedRows) % (style == WeaveStyle.TABBY ? 2 : 4);
        }
        return true;
    }

    public void swapShuttle() {
        if (stage != STAGE_WEAVING) return;
        usingAccentShuttle = !usingAccentShuttle;
        if (needsAccentSwap && isAccentRow(packedRows) == usingAccentShuttle) {
            needsAccentSwap = false;
        }
    }

    public boolean moveShuttle(float targetNorm, boolean completingStroke) {
        if (stage != STAGE_WEAVING) return false;
        repeatActive = false;
        int clamped = Math.max(0, Math.min(1000, Math.round(targetNorm * 1000f)));

        // Generous endpoint snap scaled slightly by spun yarn quality
        int snapMargin = yarnScore >= 8500 ? 115 : (yarnScore >= 5500 ? 85 : 55);
        if (completingStroke) {
            if (clamped <= snapMargin) clamped = 0;
            else if (clamped >= 1000 - snapMargin) clamped = 1000;
        }

        if (!shedOpen && style == WeaveStyle.TABBY && !rowHasLooseWeft) {
            shedOpen = true;
        }
        if (!shedOpen) {
            return false;
        }

        int prev = shuttlePos;
        shuttlePos = clamped;
        if (!rowHasLooseWeft && Math.abs(clamped - prev) >= 40) {
            rowHasLooseWeft = true;
            rowMinReach = Math.min(prev, clamped);
            rowMaxReach = Math.max(prev, clamped);
        } else if (rowHasLooseWeft) {
            rowMinReach = Math.min(rowMinReach, clamped);
            rowMaxReach = Math.max(rowMaxReach, clamped);
        }
        return true;
    }

    /** Complete an automatic pass for keyboard button / single-click shuttle convenience while honoring gaps & shed rules. */
    public boolean throwShuttleAcross() {
        if (stage != STAGE_WEAVING) return false;
        if (!shedOpen) {
            if (style.autoLinkedShed) {
                shedOpen = true;
            } else {
                return false;
            }
        }
        int target = (passStartSide == 0) ? 1000 : 0;
        if (!rowHasLooseWeft) {
            rowMinReach = shuttlePos;
            rowMaxReach = shuttlePos;
        }
        shuttlePos = target;
        rowMinReach = Math.min(rowMinReach, target);
        rowMaxReach = Math.max(rowMaxReach, target);
        rowHasLooseWeft = true;
        return true;
    }

    public boolean hasShortPassGap() {
        if (!rowHasLooseWeft) return false;
        return rowMinReach > 90 || rowMaxReach < 910;
    }

    public int shortPassGapAmount() {
        if (!rowHasLooseWeft) return 0;
        int leftGap = Math.max(0, rowMinReach);
        int rightGap = Math.max(0, 1000 - rowMaxReach);
        return Math.min(1000, leftGap + rightGap);
    }

    public boolean pullBeater(float pullNorm) {
        if (stage != STAGE_WEAVING) return false;
        int pull = Math.max(0, Math.min(1000, Math.round(pullNorm * 1000f)));
        beaterPull = pull;
        if (pull < 800) return true;

        if (!rowHasLooseWeft) {
            beaterPull = 0;
            return false;
        }

        // If stopped noticeably short, warn & leave loose row recoverable rather than packing a defect silently unless tiny
        int gap = shortPassGapAmount();
        if (gap > 160) {
            beaterPull = 200;
            return false;
        }

        commitRow(gap);
        return true;
    }

    private void commitRow(int gapPenaltyPermille) {
        int rowIdx = Math.min(MAX_TRACKED_ROWS - 1, packedRows);
        rowColors[rowIdx] = usingAccentShuttle ? 1 : 0;

        int rowQ = SimMath.ONE;
        if (gapPenaltyPermille > 0) {
            rowQ -= gapPenaltyPermille * 8;
        }
        if (style != WeaveStyle.TABBY && !shedOpen) {
            rowQ -= 1800;
        }
        int yarnGrace = yarnScore >= 8500 ? 350 : (yarnScore >= 5500 ? 0 : -450);
        rowQ = Math.max(3000, Math.min(SimMath.ONE, rowQ + yarnGrace));
        qualitySum += rowQ;
        qualityCount++;

        packedRows++;
        beaterPull = 0;
        passStartSide = (shuttlePos >= 500) ? 1 : 0;
        resetRowPassTracking();

        if (packedRows >= totalRows) {
            stage = STAGE_ROLL_UP;
            repeatActive = false;
            shedOpen = false;
            return;
        }

        // Linked shed for Tabby, deliberate shed reset for Twill / Herringbone
        if (style.autoLinkedShed) {
            shedParity = packedRows % 2;
            shedOpen = true;
        } else {
            shedOpen = false;
        }

        if (accentSpoolSeated && isAccentRow(packedRows) && !usingAccentShuttle) {
            needsAccentSwap = true;
            repeatActive = false;
        } else if (accentSpoolSeated && !isAccentRow(packedRows) && usingAccentShuttle) {
            needsAccentSwap = true;
            repeatActive = false;
        }
    }

    public boolean setRepeat(boolean enabled) {
        if (stage != STAGE_WEAVING) {
            repeatActive = false;
            return false;
        }
        if (!enabled) {
            repeatActive = false;
            return true;
        }
        if (packedRows < 1 || hasShortPassGap() || needsAccentSwap) {
            repeatActive = false;
            return false;
        }
        repeatActive = true;
        return true;
    }

    public boolean stepRepeat(int dtTicks) {
        if (!repeatActive || stage != STAGE_WEAVING) return false;
        if (needsAccentSwap || hasShortPassGap()) {
            repeatActive = false;
            return false;
        }
        repeatPhaseTick += Math.max(1, dtTicks);
        if (!shedOpen) {
            shedOpen = true;
            shedParity = packedRows % (style == WeaveStyle.TABBY ? 2 : 4);
        }
        if (repeatPhaseTick >= 10 && !rowHasLooseWeft) {
            throwShuttleAcross();
        }
        if (repeatPhaseTick >= 18) {
            repeatPhaseTick = 0;
            pullBeater(1.0f);
            return true;
        }
        return false;
    }

    public boolean rollCloth() {
        if (stage != STAGE_ROLL_UP) return false;
        stage = STAGE_DONE;
        return true;
    }

    private void resetRowPassTracking() {
        rowHasLooseWeft = false;
        rowMinReach = shuttlePos;
        rowMaxReach = shuttlePos;
    }

    private boolean isAccentRow(int rowIndex) {
        return switch (style) {
            case TABBY -> false;
            case TWILL -> rowIndex == 2 || rowIndex == 4;
            case HERRINGBONE -> rowIndex == 2 || rowIndex == 3;
        };
    }

    public boolean isDone() {
        return stage == STAGE_DONE;
    }

    public int finalScore() {
        if (qualityCount <= 0) return Math.max(4500, Math.min(9500, yarnScore));
        int avg = (int) (qualitySum / qualityCount);
        // High-grade yarn gently lifts rough weaves cleanly without breaking raw limits
        int blend = (avg * 4 + yarnScore) / 5;
        return Math.max(2500, Math.min(SimMath.ONE, blend));
    }

    public WeaveStyle style() {
        return style;
    }

    public int stage() {
        return stage;
    }

    public boolean mainSpoolSeated() {
        return mainSpoolSeated;
    }

    public boolean accentSpoolSeated() {
        return accentSpoolSeated;
    }

    public int warpTension() {
        return warpTension;
    }

    public int totalRows() {
        return totalRows;
    }

    public int packedRows() {
        return packedRows;
    }

    public boolean shedOpen() {
        return shedOpen;
    }

    public int shedParity() {
        return shedParity;
    }

    public float shuttleNorm() {
        return shuttlePos / 1000f;
    }

    public int passStartSide() {
        return passStartSide;
    }

    public boolean rowHasLooseWeft() {
        return rowHasLooseWeft;
    }

    public float rowMinNorm() {
        return rowMinReach / 1000f;
    }

    public float rowMaxNorm() {
        return rowMaxReach / 1000f;
    }

    public boolean usingAccentShuttle() {
        return usingAccentShuttle;
    }

    public boolean needsAccentSwap() {
        return needsAccentSwap;
    }

    public boolean repeatActive() {
        return repeatActive;
    }

    public float beaterPullNorm() {
        return beaterPull / 1000f;
    }

    public int rowColor(int rowIdx) {
        return rowIdx >= 0 && rowIdx < MAX_TRACKED_ROWS ? rowColors[rowIdx] : 0;
    }

    public int yarnScore() {
        return yarnScore;
    }

    public int[] saveState() {
        int[] out = new int[30];
        out[0] = STATE_MAGIC;
        out[1] = style.ordinal();
        out[2] = stage;
        out[3] = units;
        out[4] = yarnScore;
        out[5] = warpTension;
        out[6] = totalRows;
        out[7] = packedRows;
        out[8] = shedParity;
        out[9] = shuttlePos;
        out[10] = passStartSide;
        out[11] = rowMinReach;
        out[12] = rowMaxReach;
        out[13] = beaterPull;
        out[14] = (mainSpoolSeated ? 1 : 0)
                | (accentSpoolSeated ? 2 : 0)
                | (shedOpen ? 4 : 0)
                | (rowHasLooseWeft ? 8 : 0)
                | (usingAccentShuttle ? 16 : 0)
                | (needsAccentSwap ? 32 : 0)
                | (repeatActive ? 64 : 0);
        out[15] = qualityCount;
        out[16] = qualityCount > 0 ? (int) (qualitySum / qualityCount) : SimMath.ONE;
        out[17] = repeatPhaseTick;
        for (int i = 0; i < MAX_TRACKED_ROWS; i++) {
            out[18 + i] = rowColors[i];
        }
        return out;
    }

    public static HandsOnWeaving loadState(int[] raw, WeaveStyle fallbackStyle, int fallbackUnits, int fallbackYarnScore) {
        if (raw != null && raw.length >= 30 && raw[0] == STATE_MAGIC) {
            WeaveStyle st = WeaveStyle.byOrdinal(raw[1]);
            HandsOnWeaving sim = new HandsOnWeaving(st, raw[3], raw[4]);
            sim.stage = Math.max(STAGE_SEAT_SPOOLS, Math.min(STAGE_DONE, raw[2]));
            sim.warpTension = Math.max(0, Math.min(1000, raw[5]));
            sim.totalRows = Math.max(1, Math.min(MAX_TRACKED_ROWS, raw[6]));
            sim.packedRows = Math.max(0, Math.min(sim.totalRows, raw[7]));
            sim.shedParity = Math.max(0, Math.min(3, raw[8]));
            sim.shuttlePos = Math.max(0, Math.min(1000, raw[9]));
            sim.passStartSide = raw[10] == 1 ? 1 : 0;
            sim.rowMinReach = Math.max(0, Math.min(1000, raw[11]));
            sim.rowMaxReach = Math.max(0, Math.min(1000, raw[12]));
            sim.beaterPull = Math.max(0, Math.min(1000, raw[13]));
            int flags = raw[14];
            sim.mainSpoolSeated = (flags & 1) != 0;
            sim.accentSpoolSeated = (flags & 2) != 0;
            sim.shedOpen = (flags & 4) != 0;
            sim.rowHasLooseWeft = (flags & 8) != 0;
            sim.usingAccentShuttle = (flags & 16) != 0;
            sim.needsAccentSwap = (flags & 32) != 0;
            sim.repeatActive = (flags & 64) != 0;
            sim.qualityCount = Math.max(0, raw[15]);
            int avg = Math.max(2500, Math.min(SimMath.ONE, raw[16]));
            sim.qualitySum = (long) sim.qualityCount * avg;
            sim.repeatPhaseTick = Math.max(0, raw[17]);
            for (int i = 0; i < MAX_TRACKED_ROWS; i++) {
                sim.rowColors[i] = raw[18 + i];
            }
            return sim;
        }
        // Migrate legacy v1 WeavingSimulation state cleanly
        HandsOnWeaving migrated = new HandsOnWeaving(fallbackStyle, fallbackUnits, fallbackYarnScore);
        if (raw != null && raw.length >= 2) {
            migrated.mainSpoolSeated = true;
            migrated.warpTension = 1000;
            migrated.stage = STAGE_WEAVING;
            migrated.shedOpen = true;
            int oldRows = Math.max(0, Math.min(migrated.totalRows - 1, raw[0]));
            migrated.packedRows = oldRows;
            migrated.qualityCount = oldRows;
            migrated.qualitySum = oldRows * 8000L;
        }
        return migrated;
    }
}
