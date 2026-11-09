package com.digalco.erp.catalog.domain.valueobjects;

import com.digalco.erp.shared.domain.valueobjects.name.InvalidNameException;

public record ProductName(String value) {

    public ProductName {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static ProductName create(String value) {
        if (value == null || value.isBlank()) {
            throw new InvalidNameException("productName");
        }
        return new ProductName(value.trim());
    }
}
