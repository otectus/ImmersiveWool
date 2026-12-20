package com.otectus.immersivewool;

import com.otectus.immersivewool.material.YarnGrade;
import com.otectus.immersivewool.minigame.Craftsmanship;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CraftsmanshipTest {
    private static final int CAP = 25;

    @Test
    void specExamplesForASixteenWoolBatch() {
        assertEquals(0, Craftsmanship.bonusWool(16, 0, CAP));
        assertEquals(0, Craftsmanship.bonusWool(16, 50, CAP));
        assertEquals(1, Craftsmanship.bonusWool(16, 70, CAP));
        assertEquals(2, Craftsmanship.bonusWool(16, 85, CAP));
        assertEquals(4, Craftsmanship.bonusWool(16, 100, CAP));
        assertEquals(4, Craftsmanship.maxBonusWool(16, CAP));
    }

    @Test
    void integerFormMatchesTheSpecificationForEveryQualityAndCount() {
        for (int n = 1; n <= 16; n++) {
            for (int q = 0; q <= 100; q++) {
                int expected = n * Math.max(0, q - 50) / 200;
                assertEquals(expected, Craftsmanship.bonusWool(n, q, CAP), "N=" + n + " Q=" + q);
            }
        }
    }

    @Test
    void smallBatchesAreHonestAboutWholeBlocks() {
        // Counts 1, 3, 4, 15, 16 at perfect craftsmanship.
        assertEquals(0, Craftsmanship.bonusWool(1, 100, CAP));
        assertEquals(0, Craftsmanship.bonusWool(3, 100, CAP));
        assertEquals(1, Craftsmanship.bonusWool(4, 100, CAP));
        assertEquals(3, Craftsmanship.bonusWool(15, 100, CAP));
        assertEquals(4, Craftsmanship.bonusWool(16, 100, CAP));
    }

    @Test
    void bonusNeverExceedsAQuarterAndCapIsClamped() {
        for (int n = 1; n <= 16; n++) {
            assertTrue(Craftsmanship.bonusWool(n, 100, 90) <= n / 4, "cap above 25 is clamped");
            assertEquals(0, Craftsmanship.bonusWool(n, 100, 0));
            assertEquals(0, Craftsmanship.bonusWool(n, 100, -5));
        }
    }

    @Test
    void qualityUsesRationalArithmetic() {
        // S = 80 (Fine), W = 90: (80 + 180) / 3 = 86.67 -> 86
        assertEquals(86, Craftsmanship.quality(YarnGrade.FINE, 64, 90));
        assertEquals(100, Craftsmanship.quality(YarnGrade.MASTERWORK, 4, 100));
        assertEquals(6, Craftsmanship.quality(YarnGrade.CRUDE, 4, 0));
        assertEquals(0, Craftsmanship.quality(YarnGrade.CRUDE, 0, 100), "no yarn, no quality");
    }

    @Test
    void mixedGradesAreWeightedWithoutPrematureRounding() {
        // 4 Crude (20) + 8 Masterwork (100): weighted 880 over 12; W = 71 -> (880 + 2*71*12) / 36 = 2584 / 36 = 71.78 -> 71
        Map<YarnGrade, Integer> mix = new EnumMap<>(YarnGrade.class);
        mix.put(YarnGrade.CRUDE, 4);
        mix.put(YarnGrade.MASTERWORK, 8);
        assertEquals(71, Craftsmanship.quality(mix, 71));
        // 4 Standard (50) + 4 Fine (80) + 4 Masterwork (100): weighted 920 over 12 = 76.67; W = 80
        // Exact: (920 + 2*80*12) / 36 = 2840 / 36 = 78.89 -> 78. Rounding S to 77 first would give (77+160)/3 = 79.
        mix.clear();
        mix.put(YarnGrade.STANDARD, 4);
        mix.put(YarnGrade.FINE, 4);
        mix.put(YarnGrade.MASTERWORK, 4);
        assertEquals(78, Craftsmanship.quality(mix, 80));
    }

    @Test
    void splittingIdenticalBatchesCanNotIncreaseTheBonus() {
        for (YarnGrade grade : YarnGrade.values()) {
            for (int w = 0; w <= 100; w++) {
                for (int total = 2; total <= 16; total++) {
                    int q = Craftsmanship.quality(grade, total * 4L, w);
                    int whole = Craftsmanship.bonusWool(total, q, CAP);
                    for (int a = 1; a < total; a++) {
                        int b = total - a;
                        int qa = Craftsmanship.quality(grade, a * 4L, w);
                        int qb = Craftsmanship.quality(grade, b * 4L, w);
                        int split = Craftsmanship.bonusWool(a, qa, CAP) + Craftsmanship.bonusWool(b, qb, CAP);
                        assertTrue(split <= whole, grade + " W=" + w + " " + a + "+" + b);
                    }
                }
            }
        }
    }

    @Test
    void poorPlayStillPaysTheGuaranteedOutput() {
        int q = Craftsmanship.quality(YarnGrade.CRUDE, 64, 0);
        assertEquals(16, 16 + Craftsmanship.bonusWool(16, q, CAP));
    }

    @Test
    void nominalWearIsOnePointPerFourUnitsRoundedUp() {
        assertEquals(0, Craftsmanship.nominalWear(0));
        assertEquals(1, Craftsmanship.nominalWear(1));
        assertEquals(1, Craftsmanship.nominalWear(3));
        assertEquals(1, Craftsmanship.nominalWear(4));
        assertEquals(2, Craftsmanship.nominalWear(5));
        assertEquals(4, Craftsmanship.nominalWear(15));
        assertEquals(4, Craftsmanship.nominalWear(16));
    }

    @Test
    void gradeBoundaries() {
        assertEquals(YarnGrade.CRUDE, YarnGrade.fromScore(0));
        assertEquals(YarnGrade.CRUDE, YarnGrade.fromScore(34));
        assertEquals(YarnGrade.STANDARD, YarnGrade.fromScore(35));
        assertEquals(YarnGrade.STANDARD, YarnGrade.fromScore(69));
        assertEquals(YarnGrade.FINE, YarnGrade.fromScore(70));
        assertEquals(YarnGrade.FINE, YarnGrade.fromScore(89));
        assertEquals(YarnGrade.MASTERWORK, YarnGrade.fromScore(90));
        assertEquals(YarnGrade.MASTERWORK, YarnGrade.fromScore(100));
        assertEquals(YarnGrade.CRUDE, YarnGrade.fromScore(-7));
        assertEquals(YarnGrade.MASTERWORK, YarnGrade.fromScore(140));
        assertEquals(20, YarnGrade.CRUDE.representativeScore());
        assertEquals(50, YarnGrade.STANDARD.representativeScore());
        assertEquals(80, YarnGrade.FINE.representativeScore());
        assertEquals(100, YarnGrade.MASTERWORK.representativeScore());
        for (YarnGrade grade : YarnGrade.values()) assertEquals(grade, YarnGrade.byName(grade.serializedName()));
    }

    @Test
    void gradedYarnYieldsAtMostTwoAndAHalfStringPerFourYarn() {
        // 64 yarn -> 16 base wool + at most 4 bonus = 20 wool -> unravelled at 2 string each = 40 string.
        int maxWool = 16 + Craftsmanship.maxBonusWool(16, CAP);
        assertEquals(20, maxWool);
        assertEquals(40, maxWool * 2);
        // 40 string per 64 yarn is 2.5 per 4 yarn; string never returns to graded yarn, so the loop is closed.
        assertTrue(maxWool * 2 * 4 <= 64 * 5 / 2 * 1, "at most 2.5 string per 4 yarn");
    }
}
