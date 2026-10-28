package com.digalco.erp.shared.domain.valueobjects.identity;

import com.digalco.erp.shared.domain.exception.InvalidProductSkuException;

public record ProductSku(String value) {

    public static final int MAX_LENGTH = 20;

    public ProductSku {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static ProductSku create(String value) {
        if (value == null) {
            throw new InvalidProductSkuException(value, "must not be null");
        }
        if (value.isBlank()) {
            throw new InvalidProductSkuException(value, "must not be blank");
        }
        if (value.length() > MAX_LENGTH) {
            throw new InvalidProductSkuException(value, "must not exceed " + MAX_LENGTH + " characters");
        }
        return new ProductSku(value);
    }
}
