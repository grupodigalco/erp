package com.digalco.erp.shared.infrastructure.erp.wingest.currency;

import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.money.InvalidCurrencyException;

public final class CurrencyColumnCodes {

    public static final String EMPTY_SENTINEL = "   ";
    public static final String USD_CODE = "002";
    public static final String GBP_CODE = "003";

    private CurrencyColumnCodes() {
    }

    public static String codeOf(Currency currency) {
        if (currency == null) {
            return EMPTY_SENTINEL;
        }
        return switch (currency) {
            case EUR -> EMPTY_SENTINEL;
            case USD -> USD_CODE;
            case GBP -> GBP_CODE;
        };
    }

    public static Currency currencyOf(String wingestCode) {
        if (wingestCode == null) {
            return Currency.EUR;
        }
        String trimmed = wingestCode.trim();
        if (trimmed.isEmpty()) {
            return Currency.EUR;
        }
        return switch (trimmed) {
            case USD_CODE -> Currency.USD;
            case GBP_CODE -> Currency.GBP;
            default -> throw new InvalidCurrencyException(wingestCode);
        };
    }
}
