package com.digalco.erp.purchase.note.domain.model.vo;

import com.digalco.erp.purchase.note.domain.exception.InvalidObservationTextException;

public record ObservationText(String value) {

    public ObservationText {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static ObservationText create(String value) {
        if (value == null || value.isBlank()) {
            throw new InvalidObservationTextException(String.valueOf(value), "must not be blank");
        }
        return new ObservationText(value);
    }
}
