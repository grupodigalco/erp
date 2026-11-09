package com.digalco.erp.purchase.domain.model.vo;

import com.digalco.erp.purchase.domain.exception.InvalidPurchaseNoteValueException;
import com.digalco.erp.shared.domain.valueobjects.money.DecimalScales;

import java.math.BigDecimal;

public record MonetaryAmount(BigDecimal value) {

    public MonetaryAmount {
        // Compact constructor intentionally empty. See ADR-007.
    }

    // A negative amount is rejected: the purchase note has no credit or rectifying series, so a
    // negative monetary amount is not representable (ADR-054).
    public static MonetaryAmount create(BigDecimal value) {
        if (value == null) {
            throw new InvalidPurchaseNoteValueException("monetary amount must not be null");
        }
        if (value.signum() < 0) {
            throw new InvalidPurchaseNoteValueException("monetary amount must not be negative");
        }
        return new MonetaryAmount(DecimalScales.scale(value, DecimalScales.MONEY_SCALE));
    }

    public MonetaryAmount plus(MonetaryAmount other) {
        return new MonetaryAmount(DecimalScales.scale(value.add(other.value()), DecimalScales.MONEY_SCALE));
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
