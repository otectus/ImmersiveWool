package com.otectus.immersivewool.minigame;

import com.otectus.immersivewool.material.YarnGrade;

import java.util.Map;

/**
 * Integer craftsmanship and yield arithmetic (spec 8, "Craftsmanship and yield"). Everything is exact integer math:
 * no floating point reaches a floor, so every platform computes the same bonus.
 *
 * <pre>
 * Q          = floor((sum(yarnCount x gradeScore) + 2 x W x totalYarn) / (3 x totalYarn))
 * bonusWool  = floor(N x maxBonusPercent x max(0, Q - 50) / (50 x 100))
 * </pre>
 * With the default 25 % cap the bonus is {@code floor(N x max(0, Q - 50) / 200)}.
 */
public final class Craftsmanship {
    /** The shipped economy never pays more than a quarter extra. */
    public static final int MAX_BONUS_PERCENT_CAP = 25;
    /** Durability units charged per point of nominal wear: one point per four material units, rounded up. */
    public static final int UNITS_PER_WEAR_POINT = 4;

    /** Count-weighted craftsmanship of yarn with a single grade. */
    public static int quality(YarnGrade grade, long yarnCount, int weavingScore) {
        return quality((long) grade.representativeScore() * yarnCount, yarnCount, weavingScore);
    }

    /** Count-weighted craftsmanship of mixed grades, without rounding the yarn average first. */
    public static int quality(Map<YarnGrade, Integer> yarnByGrade, int weavingScore) {
        long weighted = 0;
        long total = 0;
        for (Map.Entry<YarnGrade, Integer> entry : yarnByGrade.entrySet()) {
            int count = Math.max(0, entry.getValue());
            weighted += (long) entry.getKey().representativeScore() * count;
            total += count;
        }
        return quality(weighted, total, weavingScore);
    }

    /**
     * @param weightedGradeSum sum over the reserved yarn of count x representative score
     * @param totalYarn        number of reserved yarn
     * @param weavingScore     weaving score W, 0..100
     */
    public static int quality(long weightedGradeSum, long totalYarn, int weavingScore) {
        if (totalYarn <= 0) return 0;
        long w = clamp(weavingScore, 0, 100);
        long numerator = weightedGradeSum + 2L * w * totalYarn;
        long q = numerator / (3L * totalYarn);
        return (int) clamp(q, 0, 100);
    }

    /** The count-weighted representative yarn score S, rounded down (display only; Q never uses it). */
    public static int representativeYarnScore(long weightedGradeSum, long totalYarn) {
        return totalYarn <= 0 ? 0 : (int) (weightedGradeSum / totalYarn);
    }

    /** Extra wool earned by a batch of {@code baseWool} guaranteed blocks at craftsmanship {@code quality}. */
    public static int bonusWool(int baseWool, int quality, int maxBonusPercent) {
        if (baseWool <= 0) return 0;
        long pct = clamp(maxBonusPercent, 0, MAX_BONUS_PERCENT_CAP);
        long excess = Math.max(0, clamp(quality, 0, 100) - 50);
        return (int) ((long) baseWool * pct * excess / (50L * 100L));
    }

    /** The bonus ceiling shown before Start and reserved as output capacity. */
    public static int maxBonusWool(int baseWool, int maxBonusPercent) {
        return bonusWool(baseWool, 100, maxBonusPercent);
    }

    /** Nominal tool wear of a committed job: {@code ceil(materialUnits / 4)}. */
    public static int nominalWear(int materialUnits) {
        if (materialUnits <= 0) return 0;
        return (materialUnits + UNITS_PER_WEAR_POINT - 1) / UNITS_PER_WEAR_POINT;
    }

    private static long clamp(long value, long min, long max) {
        return Math.max(min, Math.min(max, value));
    }

    private Craftsmanship() {}
}
