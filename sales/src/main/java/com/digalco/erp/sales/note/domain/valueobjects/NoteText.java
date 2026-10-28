package com.digalco.erp.sales.note.domain.valueobjects;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;

public record NoteText(String value) {

    public NoteText {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static NoteText create(String value) {
        if (value == null || value.isBlank()) {
            throw new InvalidSalesNoteValueException("note", String.valueOf(value),
                    "must not be blank");
        }
        return new NoteText(value);
    }
}
