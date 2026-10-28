package com.digalco.erp.sales.note.domain.valueobjects;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;

public record NoteNumber(int value) {

    public NoteNumber {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static NoteNumber create(int value) {
        if (value <= 0) {
            throw new InvalidSalesNoteValueException("number", String.valueOf(value),
                    "must be greater than 0");
        }
        return new NoteNumber(value);
    }
}
