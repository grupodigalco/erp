package com.digalco.erp.customer.infrastructure.external.wingest.mapper.others;

import com.digalco.erp.customer.domain.valueobjects.Currency;

public final class CurrencyColumnTranslator {

    private CurrencyColumnTranslator() {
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
}