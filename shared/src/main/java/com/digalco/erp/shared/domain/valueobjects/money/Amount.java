package com.digalco.erp.shared.domain.valueobjects.money;

import java.math.BigDecimal;

public record Amount(BigDecimal value, Currency currency) {

    public Amount {
        // Compact constructor intentionally empty. See ADR-007.
    }

    // An amount with more decimals than the money scale is rounded, never rejected: the payload of
    // Datom is a contract and a third decimal must not break the synchronization (ADR-054).
    public static Amount create(BigDecimal value, Currency currency) {
        if (value == null) {
            throw new InvalidAmountException(null, "value must not be null");
        }
        if (currency == null) {
            throw new InvalidAmountException(value, "currency must not be null");
        }
        if (value.signum() < 0) {
            throw new InvalidAmountException(value, "negative");
        }
        return new Amount(DecimalScales.scale(value, DecimalScales.MONEY_SCALE), currency);
    }
}
