package com.digalco.erp.purchase.domain.model.vo;

public record ProviderCode(String value) {

    public ProviderCode {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static ProviderCode create(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("provider code must not be blank");
        }
        return new ProviderCode(raw.trim());
    }
}
