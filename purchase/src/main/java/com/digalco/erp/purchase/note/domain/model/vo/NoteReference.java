package com.digalco.erp.purchase.note.domain.model.vo;

import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteValueException;

public record NoteReference(String value) {

    public NoteReference {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static NoteReference create(String value) {
        if (value == null || value.isBlank()) {
            throw new InvalidPurchaseNoteValueException("reference", String.valueOf(value),
                    "must not be blank");
        }
        return new NoteReference(value);
    }
}
