package com.digalco.erp.shared.domain.valueobjects.fiscal;

public record Exercise(int value) {

    private static final int TWO_DIGIT_MIN = 10;

    private static final int TWO_DIGIT_MAX = 99;

    private static final int FOUR_DIGIT_MIN = 1000;

    private static final int FOUR_DIGIT_MAX = 9999;

    public Exercise {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static Exercise create(int value) {
        if (!hasTwoOrFourDigits(value)) {
            throw new InvalidExerciseException(value, "must have 2 or 4 digits");
        }
        return new Exercise(value);
    }

    private static boolean hasTwoOrFourDigits(int value) {
        boolean twoDigits = value >= TWO_DIGIT_MIN && value <= TWO_DIGIT_MAX;
        boolean fourDigits = value >= FOUR_DIGIT_MIN && value <= FOUR_DIGIT_MAX;
        return twoDigits || fourDigits;
    }
}
