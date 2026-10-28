package com.digalco.erp.sales.note.domain.valueobjects;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import java.math.BigDecimal;

public record ExchangeRate(BigDecimal rate) {

    public static final ExchangeRate ONE = new ExchangeRate(BigDecimal.ONE);

    public ExchangeRate {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static ExchangeRate create(BigDecimal rate) {
        if (rate == null) {
            throw new InvalidSalesNoteValueException("exchangeRate", null, "must not be null");
        }
        if (rate.signum() <= 0) {
            throw new InvalidSalesNoteValueException("exchangeRate", rate.toPlainString(),
                    "must be greater than 0");
        }
        // Stripping the trailing zeros makes the representation canonical, so 1.00 and 1.0 are the
        // same rate and create(new BigDecimal("1.00")) equals ExchangeRate.ONE.
        BigDecimal normalized = rate.stripTrailingZeros();
        if (normalized.scale() < 0) {
            normalized = normalized.setScale(0);
        }
        return new ExchangeRate(normalized);
    }

    public static ExchangeRate forCurrency(Currency currency, BigDecimal rate) {
        if (currency == null) {
            throw new InvalidSalesNoteValueException("currency", null, "must not be null");
        }
        // The euro is the reference currency, so its official rate is always 1.
        if (currency == Currency.EUR) {
            return ONE;
        }
        return create(rate);
    }
}
