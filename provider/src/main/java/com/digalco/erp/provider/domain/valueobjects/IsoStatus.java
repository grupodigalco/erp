package com.digalco.erp.provider.domain.valueobjects;

import com.digalco.erp.provider.domain.exception.InvalidIsoStatusException;

import java.util.Locale;
import java.util.Optional;

public enum IsoStatus {
    NONE,
    CERTIFICATE_APPROVED,
    HISTORY_APPROVED,
    TRIAL_APPROVED,
    REJECTED_APPROVED,
    REJECTED;

    public static IsoStatus parse(String raw) {
        if (raw == null) {
            throw new InvalidIsoStatusException(raw, "must not be null");
        }
        if (raw.isBlank()) {
            throw new InvalidIsoStatusException(raw, "must not be blank");
        }
        return findByValue(raw)
                .orElseThrow(() -> new InvalidIsoStatusException(raw, "unknown iso status"));
    }

    // The wire value is the constant name: the REST contract with Datom is English-only,
    // so there is nothing to translate. Lookups are case-insensitive because Datom may
    // send either case.
    public static Optional<IsoStatus> findByValue(String value) {
        if (value == null) {
            return Optional.empty();
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        for (IsoStatus status : values()) {
            if (status.name().equals(normalized)) {
                return Optional.of(status);
            }
        }
        return Optional.empty();
    }
}
