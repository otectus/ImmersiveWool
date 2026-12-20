package com.otectus.immersivewool.minigame;

/**
 * Carding and spinning (spec 7). Carding counts held-Card steps until the fibres are aligned; time spent inactive
 * does not count, and the scored phase never starts behind the player's back. Spinning holds Feed against the
 * wheel's pull to keep the strand's tension inside a broad band whose centre drifts slowly between seeded waypoints.
 *
 * <p>Every scored step inside the band earns full credit; outside it, credit falls linearly to zero over
 * {@link SpinningParams#falloff()}. The first {@link SpinningParams#teachTicks()} spinning steps teach and are not
 * scored. Slack and over-tension only change the strand and the score: nothing here can lose material.
 */
public final class SpinningSimulation implements TextileSimulation {
    public static final int PHASE_CARDING = 0;
    public static final int PHASE_SPINNING = 1;
    public static final int PHASE_DONE = 2;
    private static final int STATE_LENGTH = 8;

    private final SpinningParams params;
    private final long seed;
    private final int assist;
    private final int bandHalfWidth;
    private final int falloff;
    private final int rise;
    private final int fall;
    private final int waypointTicks;

    private int step;
    private int phase = PHASE_CARDING;
    private int cardWork;
    private int spinStep;
    private int tension = SimMath.ONE / 2;
    private long creditSum;
    private int scoredSteps;

    /**
     * @param assistPermille server-approved assistance, 1000..1500: a broader band, slower drift and gentler control.
     *                       The best possible score stays 100.
     */
    public SpinningSimulation(SpinningParams params, long seed, int assistPermille) {
        this.params = params;
        this.seed = seed;
        this.assist = SimMath.clampAssist(assistPermille);
        this.bandHalfWidth = Math.min(SimMath.ONE / 2, SimMath.scaleUp(params.bandHalfWidth(), assist));
        this.falloff = SimMath.scaleUp(params.falloff(), assist);
        this.rise = SimMath.scaleDown(params.riseRate(), assist);
        this.fall = SimMath.scaleDown(params.fallRate(), assist);
        this.waypointTicks = SimMath.scaleUp(params.driftWaypointTicks(), assist);
        this.tension = center(0);
    }

    public SpinningParams params() {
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

    public int phase() {
        return phase;
    }

    public int cardWork() {
        return cardWork;
    }

    public int spinStep() {
        return spinStep;
    }

    public int tension() {
        return tension;
    }

    public int bandHalfWidth() {
        return bandHalfWidth;
    }

    /** Fraction of carding done, 0..ONE. */
    public int cardingProgress() {
        return (int) Math.min(SimMath.ONE, (long) cardWork * SimMath.ONE / params.cardingWork());
    }

    /** Fraction of spinning done, 0..ONE. */
    public int spinningProgress() {
        return (int) Math.min(SimMath.ONE, (long) spinStep * SimMath.ONE / params.spinTicks());
    }

    /** Whether the step at {@code spinStep} is scored (after the teaching second). */
    public boolean isScoredStep(int atSpinStep) {
        return atSpinStep >= params.teachTicks();
    }

    /** Centre of the target band at a spinning step. Starts exactly in the middle and eases between waypoints. */
    public int center(int atSpinStep) {
        int index = Math.max(0, atSpinStep) / waypointTicks;
        int t = Math.max(0, atSpinStep) % waypointTicks;
        int a = waypoint(index);
        int b = waypoint(index + 1);
        return a + (int) ((long) (b - a) * SimMath.smoothstep(t, waypointTicks) / SimMath.ONE);
    }

    private int waypoint(int index) {
        if (index == 0) return SimMath.ONE / 2;
        return SimMath.ONE / 2 + SimMath.signedOffset(seed, 1, index, params.driftAmplitude());
    }

    /** Signed distance of the strand from the band: negative is slack (feed more), positive over-tension (ease off). */
    public int deviation() {
        int c = center(Math.min(spinStep, params.spinTicks() - 1));
        int d = tension - c;
        if (Math.abs(d) <= bandHalfWidth) return 0;
        return d < 0 ? d + bandHalfWidth : d - bandHalfWidth;
    }

    /** Credit of a tension value against a centre, 0..ONE. */
    public int credit(int tensionValue, int centerValue) {
        int d = Math.abs(tensionValue - centerValue);
        if (d <= bandHalfWidth) return SimMath.ONE;
        long beyond = d - bandHalfWidth;
        return (int) Math.max(0, SimMath.ONE - beyond * SimMath.ONE / falloff);
    }

    @Override
    public void advance(int inputBits) {
        if (phase == PHASE_DONE) return;
        step++;
        if (phase == PHASE_CARDING) {
            if ((inputBits & InputBits.CARD) != 0) cardWork++;
            if (cardWork >= params.cardingWork()) phase = PHASE_SPINNING;
            return;
        }
        boolean feed = (inputBits & InputBits.FEED) != 0;
        tension = Math.max(0, Math.min(SimMath.ONE, tension + (feed ? rise : -fall)));
        if (isScoredStep(spinStep)) {
            creditSum += credit(tension, center(spinStep));
            scoredSteps++;
        }
        spinStep++;
        if (spinStep >= params.spinTicks()) phase = PHASE_DONE;
    }

    @Override
    public boolean finished() {
        return phase == PHASE_DONE;
    }

    @Override
    public boolean scoredWorkStarted() {
        return phase != PHASE_CARDING;
    }

    @Override
    public int score() {
        return SimMath.score(creditSum, scoredSteps);
    }

    @Override
    public int inputMask() {
        return InputBits.SPINNING_MASK;
    }

    @Override
    public int[] saveState() {
        return new int[]{step, phase, cardWork, spinStep, tension, (int) (creditSum >>> 32), (int) creditSum, scoredSteps};
    }

    @Override
    public void loadState(int[] s) {
        if (s == null || s.length != STATE_LENGTH) throw new IllegalArgumentException("bad spinning state");
        if (s[1] < PHASE_CARDING || s[1] > PHASE_DONE || s[0] < 0 || s[2] < 0 || s[3] < 0 || s[3] > params.spinTicks()
                || s[4] < 0 || s[4] > SimMath.ONE || s[7] < 0 || s[7] > params.spinTicks()) {
            throw new IllegalArgumentException("spinning state out of range");
        }
        step = s[0];
        phase = s[1];
        cardWork = s[2];
        spinStep = s[3];
        tension = s[4];
        creditSum = ((long) s[5] << 32) | (s[6] & 0xFFFFFFFFL);
        scoredSteps = s[7];
    }

    public SpinningSimulation copy() {
        SpinningSimulation copy = new SpinningSimulation(params, seed, assist);
        copy.loadState(saveState());
        return copy;
    }
}
