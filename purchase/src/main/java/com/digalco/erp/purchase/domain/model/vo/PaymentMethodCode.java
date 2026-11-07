package com.digalco.erp.purchase.domain.model.vo;

public record PaymentMethodCode(String value) {

    private static final int MAX_LENGTH = 2;

    public PaymentMethodCode {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static PaymentMethodCode create(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("payment method code must not be blank");
        }
        String trimmed = raw.trim();
        if (trimmed.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("payment method code must have at most 2 characters: " + trimmed);
        }
        return new PaymentMethodCode(trimmed);
    }
}
