package com.digalco.erp.sales.note.domain.valueobjects;

import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.money.ExchangeRate;
import java.math.BigDecimal;

public record DocumentCurrency(Currency currency, ExchangeRate exchangeRate) {

    public DocumentCurrency {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static DocumentCurrency euro() {
        return new DocumentCurrency(Currency.EUR, ExchangeRate.ONE);
    }

    public static DocumentCurrency create(Currency currency, BigDecimal rate) {
        // A null currency means the euro by default.
        Currency resolved = currency == null ? Currency.EUR : currency;
        return new DocumentCurrency(resolved, ExchangeRate.forCurrency(resolved, rate));
    }

    // A null amount is absent rather than mismatched; the aggregate skips absent amounts before
    // calling this predicate.
    public boolean matches(Amount amount) {
        return amount != null && currency.equals(amount.currency());
    }
}
