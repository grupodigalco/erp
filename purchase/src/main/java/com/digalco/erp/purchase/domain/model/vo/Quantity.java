package com.digalco.erp.purchase.domain.model.vo;

import com.digalco.erp.purchase.domain.exception.InvalidPurchaseNoteValueException;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record Quantity(BigDecimal value) {

    private static final int SCALE = 6;

    public Quantity {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static Quantity create(BigDecimal value) {
        if (value == null) {
            throw new InvalidPurchaseNoteValueException("quantity must not be null");
        }
        return new Quantity(value.setScale(SCALE, RoundingMode.HALF_UP));
    }

    // Equality is numeric (scale-insensitive) because the bypass path may carry a BigDecimal with a different scale.
    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Quantity quantity)) {
            return false;
        }
        return value.compareTo(quantity.value()) == 0;
    }

    @Override
    public int hashCode() {
        return value.stripTrailingZeros().hashCode();
    }
}
