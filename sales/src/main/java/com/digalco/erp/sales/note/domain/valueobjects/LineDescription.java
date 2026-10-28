package com.digalco.erp.sales.note.domain.valueobjects;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;

public record LineDescription(String value) {

    public static final int MAX_LENGTH = 250;

    public LineDescription {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static LineDescription create(String value) {
        if (value == null) {
            throw new InvalidSalesNoteValueException("description", null, "must not be null");
        }
        if (value.isBlank()) {
            throw new InvalidSalesNoteValueException("description", value, "must not be blank");
        }
        if (value.length() > MAX_LENGTH) {
            throw new InvalidSalesNoteValueException("description", value,
                    "must not exceed " + MAX_LENGTH + " characters");
        }
        return new LineDescription(value);
    }
}
