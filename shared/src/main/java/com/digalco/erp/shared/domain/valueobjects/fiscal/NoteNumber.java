package com.digalco.erp.shared.domain.valueobjects.fiscal;

import com.digalco.erp.shared.domain.exception.InvalidValueException;

public record NoteNumber(int value) {

    public NoteNumber {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static NoteNumber create(int value) {
        if (value <= 0) {
            throw new InvalidValueException("number", String.valueOf(value),
                    "must be greater than 0");
        }
        return new NoteNumber(value);
    }
}
