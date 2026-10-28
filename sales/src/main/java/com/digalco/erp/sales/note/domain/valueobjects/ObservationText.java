package com.digalco.erp.sales.note.domain.valueobjects;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;

public record ObservationText(String value) {

    public ObservationText {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static ObservationText create(String value) {
        if (value == null || value.isBlank()) {
            throw new InvalidSalesNoteValueException("observation", String.valueOf(value),
                    "must not be blank");
        }
        return new ObservationText(value);
    }
}
