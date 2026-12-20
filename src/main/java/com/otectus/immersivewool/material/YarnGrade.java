package com.otectus.immersivewool.material;

import org.jetbrains.annotations.Nullable;

/**
 * The four craftsmanship grades a skein of yarn can carry. Only the grade is persisted on a stack; the exact spinning
 * score stays on the result screen and in the local history (spec 7, "Yarn grades").
 */
public enum YarnGrade {
    CRUDE("crude", 0, 20),
    STANDARD("standard", 35, 50),
    FINE("fine", 70, 80),
    MASTERWORK("masterwork", 90, 100);

    private final String serializedName;
    private final int minScore;
    private final int representativeScore;

    YarnGrade(String serializedName, int minScore, int representativeScore) {
        this.serializedName = serializedName;
        this.minScore = minScore;
        this.representativeScore = representativeScore;
    }

    public String serializedName() {
        return serializedName;
    }

    /** Lowest spinning score that earns this grade. */
    public int minScore() {
        return minScore;
    }

    /** The score this grade stands for in weaving craftsmanship (20, 50, 80, 100). */
    public int representativeScore() {
        return representativeScore;
    }

    public String translationKey() {
        return "grade.immersive_wool." + serializedName;
    }

    /** The grade for a spinning score; scores outside 0..100 are clamped first. */
    public static YarnGrade fromScore(int score) {
        int clamped = Math.max(0, Math.min(100, score));
        YarnGrade result = CRUDE;
        for (YarnGrade grade : values()) {
            if (clamped >= grade.minScore) result = grade;
        }
        return result;
    }

    @Nullable
    public static YarnGrade byName(String name) {
        for (YarnGrade grade : values()) {
            if (grade.serializedName.equals(name)) return grade;
        }
        return null;
    }
}
