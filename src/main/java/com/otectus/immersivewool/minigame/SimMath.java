package com.otectus.immersivewool.minigame;

/** Deterministic integer helpers shared by both simulations. No floating point, no platform-dependent maths. */
public final class SimMath {
    /** Fixed-point scale of tension, credit and centre values: 10 000 = 1.0. */
    public static final int ONE = 10_000;
    /** Assistance factors are carried in per-mille: 1000 = no assistance, 1500 = the shipped cap. */
    public static final int ASSIST_NONE = 1000;
    public static final int ASSIST_HARD_CAP = 2000;

    /** SplitMix64 finaliser: a fixed integer hash, identical on client and server. */
    public static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    /** A value in {@code [-amplitude, amplitude]} derived from a seed, a stream and an index. */
    public static int signedOffset(long seed, int stream, int index, int amplitude) {
        if (amplitude <= 0) return 0;
        long h = mix(seed + 0x9E3779B97F4A7C15L * (index + 1L) + 0xD1B54A32D192ED03L * (stream + 1L));
        return (int) Math.floorMod(h, 2L * amplitude + 1L) - amplitude;
    }

    /** Smoothstep {@code s^2 (3 - 2s)} of {@code t / span}, scaled to {@link #ONE}. */
    public static int smoothstep(int t, int span) {
        if (span <= 0) return ONE;
        long s = Math.max(0, Math.min(span, t)) * (long) ONE / span;
        return (int) (s * s * (3L * ONE - 2L * s) / ((long) ONE * ONE));
    }

    public static int clampAssist(int permille) {
        return Math.max(ASSIST_NONE, Math.min(ASSIST_HARD_CAP, permille));
    }

    /** {@code value x assist / 1000}, rounded to nearest. */
    public static int scaleUp(int value, int assistPermille) {
        return (int) (((long) value * assistPermille + 500L) / 1000L);
    }

    /** {@code value x 1000 / assist}, rounded to nearest, never below one. */
    public static int scaleDown(int value, int assistPermille) {
        return Math.max(1, (int) (((long) value * 1000L + assistPermille / 2) / assistPermille));
    }

    /** Rounded mean of credits (each 0..ONE) as a 0..100 score. */
    public static int score(long creditSum, int count) {
        if (count <= 0) return 0;
        long score = (creditSum + 50L * count) / (100L * count);
        return (int) Math.max(0, Math.min(100, score));
    }

    private SimMath() {}
}
