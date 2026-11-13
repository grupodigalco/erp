package com.digalco.erp.provider.domain.valueobjects;

import com.digalco.erp.provider.domain.exception.InvalidProviderTypeException;

import java.util.Locale;
import java.util.Optional;

public enum ProviderType {
    PROVIDER,
    CREDITOR,
    CARRIER;

    public static ProviderType parse(String raw) {
        if (raw == null) {
            throw new InvalidProviderTypeException(raw, "must not be null");
        }
        if (raw.isBlank()) {
            throw new InvalidProviderTypeException(raw, "must not be blank");
        }
        return findByValue(raw)
                .orElseThrow(() -> new InvalidProviderTypeException(raw, "unknown provider type"));
    }

    // The wire value is the constant name: the REST contract with Datom is English-only,
    // so there is nothing to translate. Lookups are case-insensitive because Datom may
    // send either case.
    public static Optional<ProviderType> findByValue(String value) {
        if (value == null) {
            return Optional.empty();
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        for (ProviderType type : values()) {
            if (type.name().equals(normalized)) {
                return Optional.of(type);
            }
        }
        return Optional.empty();
    }
}
