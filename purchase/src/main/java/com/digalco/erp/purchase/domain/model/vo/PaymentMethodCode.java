package com.digalco.erp.purchase.domain.model.vo;

import com.digalco.erp.purchase.domain.exception.InvalidPurchaseNoteValueException;

public record PaymentMethodCode(String value) {

    public PaymentMethodCode {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static PaymentMethodCode create(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidPurchaseNoteValueException("payment method code must not be blank");
        }
        return new PaymentMethodCode(raw.trim());
    }
}
