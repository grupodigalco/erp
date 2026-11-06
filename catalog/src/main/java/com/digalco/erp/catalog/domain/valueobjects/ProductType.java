package com.digalco.erp.catalog.domain.valueobjects;

import com.digalco.erp.catalog.domain.exception.InvalidProductTypeException;

import java.util.Locale;
import java.util.Optional;

public enum ProductType {
    CATALOG,
    SHOWCASE,
    KIT,
    PACK,
    PAVA,
    PROST,
    RESIDUE,
    SERVICE,
    EXTENSION,
    WARRANTY;

    public static ProductType parse(String raw) {
        if (raw == null) {
            throw new InvalidProductTypeException(raw, "must not be null");
        }
        if (raw.isBlank()) {
            throw new InvalidProductTypeException(raw, "must not be blank");
        }
        return findByValue(raw)
                .orElseThrow(() -> new InvalidProductTypeException(raw, "unknown product type"));
    }

    // The wire value is the constant name: the REST contract with Datom is English-only,
    // so there is nothing to translate. Lookups are case-insensitive because Datom may
    // send either case.
    public static Optional<ProductType> findByValue(String value) {
        if (value == null) {
            return Optional.empty();
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        for (ProductType type : values()) {
            if (type.name().equals(normalized)) {
                return Optional.of(type);
            }
        }
        return Optional.empty();
    }
}
