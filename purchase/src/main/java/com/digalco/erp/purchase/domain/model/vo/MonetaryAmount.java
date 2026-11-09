package com.digalco.erp.purchase.domain.model.vo;

import com.digalco.erp.purchase.domain.exception.InvalidPurchaseNoteValueException;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record MonetaryAmount(BigDecimal value) {

    private static final int SCALE = 2;

    public MonetaryAmount {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static MonetaryAmount create(BigDecimal value) {
        if (value == null) {
            throw new InvalidPurchaseNoteValueException("monetary amount must not be null");
        }
        return new MonetaryAmount(value.setScale(SCALE, RoundingMode.HALF_UP));
    }

    public MonetaryAmount plus(MonetaryAmount other) {
        return new MonetaryAmount(value.add(other.value()).setScale(SCALE, RoundingMode.HALF_UP));
    }

    public int compareTo(MonetaryAmount other) {
        return value.compareTo(other.value());
    }

    public boolean isEqualTo(MonetaryAmount other) {
        return compareTo(other) == 0;
    }

    // Equality is numeric (scale-insensitive) because the bypass path may carry a BigDecimal with a different scale.
    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof MonetaryAmount amount)) {
            return false;
        }
        return value.compareTo(amount.value()) == 0;
    }

    @Override
    public int hashCode() {
        return value.stripTrailingZeros().hashCode();
    }
}
