package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.payment;

import com.digalco.erp.shared.domain.valueobjects.payment.Currency;
import com.digalco.erp.shared.domain.valueobjects.payment.InvalidCurrencyException;

public final class ProviderCurrencyColumnTranslator {

    private ProviderCurrencyColumnTranslator() {
    }

    public static String toColumn(Currency currency) {
        if (currency == null) {
            return "   ";
        }
        return switch (currency) {
            case EUR -> "   ";
            case USD -> "002";
            case GBP -> "003";
        };
    }

    public static Currency toDomain(String wingestCode) {
        if (wingestCode == null) {
            return Currency.EUR;
        }
        String trimmed = wingestCode.trim();
        if (trimmed.isEmpty()) {
            return Currency.EUR;
        }
        return switch (trimmed) {
            case "002" -> Currency.USD;
            case "003" -> Currency.GBP;
            default -> throw new InvalidCurrencyException(wingestCode);
        };
    }
}
