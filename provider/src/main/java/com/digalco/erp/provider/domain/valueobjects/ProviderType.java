package com.digalco.erp.provider.domain.valueobjects;

import com.digalco.erp.provider.domain.exception.InvalidProviderTypeException;

import java.util.Locale;

public enum ProviderType {
    PROVIDER,
    CREDITOR,
    CARRIER;

    public static ProviderType fromCode(String code) {
        if (code == null) {
            throw new InvalidProviderTypeException(code);
        }
        String normalised = code.trim().toUpperCase(Locale.ROOT);
        if (normalised.isEmpty()) {
            throw new InvalidProviderTypeException(code);
        }
        for (ProviderType t : values()) {
            if (t.name().equals(normalised)) {
                return t;
            }
        }
        throw new InvalidProviderTypeException(code);
    }
}