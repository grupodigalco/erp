package com.digalco.erp.purchase.domain.model.vo;

public record PaymentMethodCode(String value) {

    public PaymentMethodCode {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static PaymentMethodCode create(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("payment method code must not be blank");
        }
        return new PaymentMethodCode(raw.trim());
    }
}
