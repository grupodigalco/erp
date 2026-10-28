package com.digalco.erp.shared.domain.valueobjects.money;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record Amount(BigDecimal value, Currency currency) {

    private static final int SCALE = 2;

    public Amount {
        // Compact constructor intentionally empty. See ADR-007.
    }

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
        if (value.scale() > SCALE) {
            throw new InvalidAmountException(value, "more than 2 decimals");
        }
        return new Amount(value.setScale(SCALE, RoundingMode.HALF_UP), currency);
    }
}
