package com.digalco.erp.sales.note.domain.valueobjects;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;

public record Tracking(String code, String url) {

    public Tracking {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static Tracking create(String code, String url) {
        if (code == null || code.isBlank()) {
            throw new InvalidSalesNoteValueException("tracking.code", String.valueOf(code),
                    "must not be blank");
        }
        if (url != null && url.isBlank()) {
            throw new InvalidSalesNoteValueException("tracking.url", url,
                    "must not be blank when present");
        }
        return new Tracking(code, url);
    }
}
