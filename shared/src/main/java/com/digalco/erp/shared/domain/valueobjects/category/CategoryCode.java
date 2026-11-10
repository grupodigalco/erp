package com.digalco.erp.shared.domain.valueobjects.category;

public record CategoryCode(String value) {

    public static final int MAX_LENGTH = 5;

    public CategoryCode {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static CategoryCode create(String value) {
        if (value == null || value.isBlank()) {
            throw new InvalidCategoryCodeException(String.valueOf(value), "must not be blank");
        }
        if (value.length() > MAX_LENGTH) {
            throw new InvalidCategoryCodeException(value, "must not be longer than " + MAX_LENGTH + " characters");
        }
        return new CategoryCode(value);
    }
}
