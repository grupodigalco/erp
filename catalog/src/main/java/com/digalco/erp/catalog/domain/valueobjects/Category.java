package com.digalco.erp.catalog.domain.valueobjects;

import com.digalco.erp.catalog.domain.exception.InvalidCategoryException;

public record Category(String value) {

    public Category {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static Category create(String value) {
        if (value == null) {
            throw new InvalidCategoryException(value, "must not be null");
        }
        String trimmed = value.trim();
        if (trimmed.isBlank()) {
            throw new InvalidCategoryException(value, "must not be blank");
        }
        return new Category(trimmed);
    }
}
