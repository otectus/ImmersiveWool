package com.otectus.immersivewool.minigame;

import java.util.Arrays;

/**
 * Weaving and packing (spec 8). Six rows; in each, send the shuttle through the open shed from the shown side, then
 * pack the row as the beater reaches its target. Both actions are scored against server-seeded windows. A row's
 * score is the mean of its shuttle and packing credit; the weaving score is the mean over all rows.
 *
 * <p>Presses are rising edges of the held state, so holding a key is one press. Each action resolves exactly once per
 * row: the first press inside its window is scored (a wrong-direction shuttle scores zero), later presses are ignored
 * and a window that closes unanswered counts as one miss. A missed shuttle leaves a loose row; packing still counts.
 * The final packing phase is unscored.
 */
public final class WeavingSimulation implements TextileSimulation {
    public static final int LEFT = 0;
    public static final int RIGHT = 1;
    /** Credit value of an action that has not resolved yet. */
    public static final int PENDING = -1;

    private final WeavingParams params;
    private final long seed;
    private final int assist;
    private final int startSide;
    private final int[] shuttleIdeal;
    private final int[] shuttleOpen;
    private final int[] shuttleClose;
    private final int[] packIdeal;
    private final int[] packOpen;
    private final int[] packClose;
    private final int perfect;

    private int step;
    private int prevBits;
    private final int[] shuttleCredit;
    private final int[] packCredit;

    public WeavingSimulation(WeavingParams params, long seed, int assistPermille) {
        this.params = params;
        this.seed = seed;
        this.assist = SimMath.clampAssist(assistPermille);
        int rows = params.rows();
        this.startSide = (int) Math.floorMod(SimMath.mix(seed ^ 0x5DEECE66DL), 2L);
        this.shuttleIdeal = new int[rows];
        this.shuttleOpen = new int[rows];
        this.shuttleClose = new int[rows];
        this.packIdeal = new int[rows];
        this.packOpen = new int[rows];
        this.packClose = new int[rows];
        this.perfect = SimMath.scaleUp(params.perfectHalfWidth(), assist);
        for (int r = 0; r < rows; r++) {
            int sIdeal = clamp(params.shuttleIdeal() + SimMath.signedOffset(seed, 2, r, params.idealJitter()),
                    params.shuttleOpen(), params.shuttleClose());
            int pIdeal = clamp(params.packIdeal() + SimMath.signedOffset(seed, 3, r, params.idealJitter()),
                    params.packOpen(), params.packClose());
            int sOpen = Math.max(0, sIdeal - SimMath.scaleUp(sIdeal - params.shuttleOpen(), assist));
            int sClose = sIdeal + SimMath.scaleUp(params.shuttleClose() - sIdeal, assist);
            int pOpen = pIdeal - SimMath.scaleUp(pIdeal - params.packOpen(), assist);
            int pClose = Math.min(params.rowTicks() - 1, pIdeal + SimMath.scaleUp(params.packClose() - pIdeal, assist));
            if (sClose >= pOpen) {
                int mid = (sIdeal + pIdeal) / 2;
                sClose = Math.min(sClose, mid);
                pOpen = Math.max(pOpen, mid + 1);
            }
            shuttleIdeal[r] = sIdeal;
            shuttleOpen[r] = sOpen;
            shuttleClose[r] = sClose;
            packIdeal[r] = pIdeal;
            packOpen[r] = pOpen;
            packClose[r] = pClose;
        }
        this.shuttleCredit = new int[rows];
        this.packCredit = new int[rows];
        Arrays.fill(shuttleCredit, PENDING);
        Arrays.fill(packCredit, PENDING);
    }

    public WeavingParams params() {
        return params;
    }

    public long seed() {
        return seed;
    }

    public int assist() {
        return assist;
    }

    @Override
    public int step() {
        return step;
    }

    public int totalSteps() {
        return params.scoredTicks() + params.finishTicks();
    }

    /** The row being woven at a step, or {@code rows()} during the packing finish. */
    public int rowAt(int atStep) {
        return Math.min(params.rows(), Math.max(0, atStep) / params.rowTicks());
    }

    public int tickInRow(int atStep) {
        return Math.max(0, atStep) % params.rowTicks();
    }

    /** Side the shuttle must be sent from in a row: {@link #LEFT} or {@link #RIGHT}; alternates every row. */
    public int expectedSide(int row) {
        return (startSide + row) % 2;
    }

    public int shuttleIdeal(int row) {
        return shuttleIdeal[row];
    }

    public int shuttleOpen(int row) {
        return shuttleOpen[row];
    }

    public int shuttleClose(int row) {
        return shuttleClose[row];
    }

    public int packIdeal(int row) {
        return packIdeal[row];
    }

    public int packOpen(int row) {
        return packOpen[row];
    }

    public int packClose(int row) {
        return packClose[row];
    }

    public int perfectHalfWidth() {
        return perfect;
    }

    public int shuttleCredit(int row) {
        return shuttleCredit[row];
    }

    public int packCredit(int row) {
        return packCredit[row];
    }

    /** True if the row's shuttle resolved as a miss or a wrong direction (the row is shown loose). */
    public boolean looseRow(int row) {
        return shuttleCredit[row] == 0;
    }

    @Override
    public void advance(int inputBits) {
        if (finished()) return;
        int bits = inputBits & InputBits.WEAVING_MASK;
        int pressed = bits & ~prevBits;
        prevBits = bits;
        if (step < params.scoredTicks()) {
            int r = rowAt(step);
            int t = tickInRow(step);
            boolean shuttleWindow = shuttleCredit[r] == PENDING && t >= shuttleOpen[r] && t <= shuttleClose[r];
            boolean packWindow = packCredit[r] == PENDING && t >= packOpen[r] && t <= packClose[r];
            if ((pressed & InputBits.WORK) != 0) {
                if (shuttleWindow) pressed |= expectedSide(r) == LEFT ? InputBits.SHUTTLE_LEFT : InputBits.SHUTTLE_RIGHT;
                else if (packWindow) pressed |= InputBits.PACK;
            }
            if (shuttleWindow) {
                int sides = pressed & (InputBits.SHUTTLE_LEFT | InputBits.SHUTTLE_RIGHT);
                if (sides != 0) {
                    int expected = expectedSide(r) == LEFT ? InputBits.SHUTTLE_LEFT : InputBits.SHUTTLE_RIGHT;
                    shuttleCredit[r] = sides == expected ? credit(t, shuttleIdeal[r], shuttleOpen[r], shuttleClose[r]) : 0;
                } else if (t == shuttleClose[r]) {
                    shuttleCredit[r] = 0;
                }
            }
            if (packWindow) {
                if ((pressed & InputBits.PACK) != 0) {
                    packCredit[r] = credit(t, packIdeal[r], packOpen[r], packClose[r]);
                } else if (t == packClose[r]) {
                    packCredit[r] = 0;
                }
            }
            // A window can never be skipped: a row that ends with an open action resolves it as a miss.
            if (t == params.rowTicks() - 1) {
                if (shuttleCredit[r] == PENDING) shuttleCredit[r] = 0;
                if (packCredit[r] == PENDING) packCredit[r] = 0;
            }
        }
        step++;
    }

    /** Timing credit, 0..ONE: full inside the perfect zone, falling linearly to a sliver at the window edge. */
    private int credit(int t, int ideal, int open, int close) {
        int d = Math.abs(t - ideal);
        if (d <= perfect) return SimMath.ONE;
        int edge = (t < ideal ? ideal - open : close - ideal) + 1;
        if (edge <= perfect) return SimMath.ONE;
        long credit = (long) SimMath.ONE * (edge - d) / (edge - perfect);
        return (int) Math.max(0, Math.min(SimMath.ONE, credit));
    }

    @Override
    public boolean finished() {
        return step >= totalSteps();
    }

    @Override
    public boolean scoredWorkStarted() {
        return step > 0;
    }

    /** Row score, 0..ONE; unresolved actions count as zero. */
    public int rowScore(int row) {
        return (Math.max(0, shuttleCredit[row]) + Math.max(0, packCredit[row])) / 2;
    }

    @Override
    public int score() {
        long sum = 0;
        for (int r = 0; r < params.rows(); r++) sum += rowScore(r);
        return SimMath.score(sum, params.rows());
    }

    @Override
    public int inputMask() {
        return InputBits.WEAVING_MASK;
    }

    @Override
    public int[] saveState() {
        int rows = params.rows();
        int[] state = new int[2 + 2 * rows];
        state[0] = step;
        state[1] = prevBits;
        System.arraycopy(shuttleCredit, 0, state, 2, rows);
        System.arraycopy(packCredit, 0, state, 2 + rows, rows);
        return state;
    }

    @Override
    public void loadState(int[] s) {
        int rows = params.rows();
        if (s == null || s.length != 2 + 2 * rows) throw new IllegalArgumentException("bad weaving state");
        if (s[0] < 0 || s[0] > totalSteps() || (s[1] & ~InputBits.WEAVING_MASK) != 0) {
            throw new IllegalArgumentException("weaving state out of range");
        }
        for (int i = 2; i < s.length; i++) {
            if (s[i] < PENDING || s[i] > SimMath.ONE) throw new IllegalArgumentException("weaving credit out of range");
        }
        step = s[0];
        prevBits = s[1];
        System.arraycopy(s, 2, shuttleCredit, 0, rows);
        System.arraycopy(s, 2 + rows, packCredit, 0, rows);
    }

    public WeavingSimulation copy() {
        WeavingSimulation copy = new WeavingSimulation(params, seed, assist);
        copy.loadState(saveState());
        return copy;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
