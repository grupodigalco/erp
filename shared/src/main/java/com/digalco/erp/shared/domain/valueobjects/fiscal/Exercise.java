package com.digalco.erp.shared.domain.valueobjects.fiscal;

public record Exercise(int value) {

    private static final int MIN = 1900;

    private static final int MAX = 2100;

    public Exercise {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static Exercise create(int value) {
        if (value < MIN || value > MAX) {
            throw new InvalidExerciseException(value, "must be between " + MIN + " and " + MAX);
        }
        return new Exercise(value);
    }
}
