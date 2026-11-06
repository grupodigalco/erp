package com.digalco.erp.shared.domain.valueobjects.tax;

import java.util.Locale;
import java.util.Optional;

public enum ProductVatType {

    STANDARD,
    REDUCED,
    SUPER_REDUCED,
    SPECIAL,
    SUPER_REDUCED_SPECIAL;

    public static ProductVatType parse(String raw) {
        return findByValue(raw)
                .orElseThrow(() -> new InvalidProductVatTypeException(raw));
    }

    // The wire value is the constant name: the REST contract with Datom is English-only, so
    // there is nothing to translate. Lookups are case-insensitive because Datom may send either
    // case.
    public static Optional<ProductVatType> findByValue(String value) {
        if (value == null) {
            return Optional.empty();
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        for (ProductVatType type : values()) {
            if (type.name().equals(normalized)) {
                return Optional.of(type);
            }
        }
        return Optional.empty();
    }
}
