package com.digalco.erp.purchase.note.domain.model.vo;

import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteValueException;

public record Tracking(String code, String url) {

    public Tracking {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static Tracking create(String code, String url) {
        if (code == null || code.isBlank()) {
            throw new InvalidPurchaseNoteValueException("tracking.code", String.valueOf(code),
                    "must not be blank");
        }
        if (url != null && url.isBlank()) {
            throw new InvalidPurchaseNoteValueException("tracking.url", url,
                    "must not be blank when present");
        }
        return new Tracking(code, url);
    }
}
