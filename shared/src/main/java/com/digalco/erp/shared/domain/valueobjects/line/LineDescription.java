package com.digalco.erp.shared.domain.valueobjects.line;

import com.digalco.erp.shared.domain.exception.InvalidValueException;

public record LineDescription(String value) {

    public static final int MAX_LENGTH = 250;

    public LineDescription {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static LineDescription create(String value) {
        if (value == null) {
            throw new InvalidValueException("description", null, "must not be null");
        }
        if (value.isBlank()) {
            throw new InvalidValueException("description", value, "must not be blank");
        }
        if (value.length() > MAX_LENGTH) {
            throw new InvalidValueException("description", value,
                    "must not exceed " + MAX_LENGTH + " characters");
        }
        return new LineDescription(value);
    }
}
