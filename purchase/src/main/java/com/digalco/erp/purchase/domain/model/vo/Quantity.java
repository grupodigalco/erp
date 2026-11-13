package com.digalco.erp.purchase.domain.model.vo;

import com.digalco.erp.purchase.domain.exception.InvalidPurchaseNoteValueException;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record Quantity(BigDecimal value) {

    // The scale of a purchase note quantity: six decimals. It is the scale of this module and it
    // is not the scale of the sales note quantity, which is three (ADR-054).
    private static final int SCALE = 6;

    public Quantity {
        // Compact constructor intentionally empty. See ADR-007.
    }

    // A negative quantity is rejected: the quantity of a line is not negative (ADR-054).
    public static Quantity create(BigDecimal value) {
        if (value == null) {
            throw new InvalidPurchaseNoteValueException("quantity must not be null");
        }
        if (value.signum() < 0) {
            throw new InvalidPurchaseNoteValueException("quantity must not be negative");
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
