package com.digalco.erp.shared.domain.valueobjects.payment;

import com.digalco.erp.shared.domain.valueobjects.payment.InvalidCurrencyException;

import java.util.Locale;

public enum Currency {
    EUR,
    GBP,
    USD;

    public static Currency fromCode(String code) {
        if (code == null) {
            throw new InvalidCurrencyException(code);
        }
        String normalised = code.trim().toUpperCase(Locale.ROOT);
        if (normalised.isEmpty()) {
            throw new InvalidCurrencyException(code);
        }
        for (Currency c : values()) {
            if (c.name().equals(normalised)) {
                return c;
            }
        }
        throw new InvalidCurrencyException(code);
    }
}