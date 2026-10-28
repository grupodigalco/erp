package com.digalco.erp.sales.note.domain.valueobjects;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;

public record NoteReference(String value) {

    public NoteReference {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static NoteReference create(String value) {
        if (value == null || value.isBlank()) {
            throw new InvalidSalesNoteValueException("reference", String.valueOf(value),
                    "must not be blank");
        }
        return new NoteReference(value);
    }
}
