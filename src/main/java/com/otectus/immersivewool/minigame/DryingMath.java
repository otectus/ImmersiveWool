package com.otectus.immersivewool.minigame;

/**
 * Drying-rack rates and integer work accumulation (spec 6, "Fleece Drying Rack"). Rates are per-mille: 1000 = 1.0.
 * Work is accumulated in milli-work so fractional rates stay exact across saves and reloads.
 */
public final class DryingMath {
    public static final int BASE_RATE = 1000;
    public static final int SUN_BONUS = 250;
    public static final int COLD_PENALTY = 250;
    public static final int MIN_RATE = 500;
    public static final int MAX_RATE = 1500;
    /** Ticks between environment samples; work is credited for the whole interval at the sampled rate. */
    public static final int SAMPLE_INTERVAL = 20;

    /**
     * @param precipitationReaching rain (or snow) directly reaches the rack: drying pauses at rate 0
     * @param sunlit                uncovered daytime exposure without rain
     * @param cold                  a biome too cold for rain
     */
    public static int rate(boolean precipitationReaching, boolean sunlit, boolean cold) {
        if (precipitationReaching) return 0;
        int rate = BASE_RATE;
        if (sunlit) rate += SUN_BONUS;
        if (cold) rate -= COLD_PENALTY;
        return Math.max(MIN_RATE, Math.min(MAX_RATE, rate));
    }

    /** Milli-work needed for a lane: required work ticks x 1000. */
    public static long requiredMilliWork(int workTicks) {
        return (long) Math.max(1, workTicks) * 1000L;
    }

    /** Milli-work earned over {@code ticks} loaded ticks at {@code rate}. */
    public static long earned(int ticks, int rate) {
        return (long) Math.max(0, ticks) * Math.max(0, rate);
    }

    /** Progress fraction 0..ONE. */
    public static int progress(long milliWork, long requiredMilliWork) {
        if (requiredMilliWork <= 0) return SimMath.ONE;
        return (int) Math.min(SimMath.ONE, milliWork * SimMath.ONE / requiredMilliWork);
    }

    /** Effective work ticks after the server multiplier, clamped to a positive bounded range. */
    public static int effectiveTicks(int baseTicks, double multiplier) {
        double scaled = Math.max(0.0, baseTicks) * (Double.isFinite(multiplier) ? multiplier : 1.0);
        return (int) Math.max(1, Math.min(72_000, Math.round(scaled)));
    }

    private DryingMath() {}
}
