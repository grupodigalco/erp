package com.digalco.erp.sales.note.domain.valueobjects;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record Quantity(BigDecimal value) {

    private static final int SCALE = 3;

    public Quantity {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static Quantity create(BigDecimal value) {
        if (value == null) {
            throw new InvalidSalesNoteValueException("quantity", null, "must not be null");
        }
        if (value.signum() == 0) {
            throw new InvalidSalesNoteValueException("quantity", value.toPlainString(), "must not be zero");
        }
        if (value.scale() > SCALE) {
            throw new InvalidSalesNoteValueException("quantity", value.toPlainString(),
                    "more than 3 decimals");
        }
        return new Quantity(value.setScale(SCALE, RoundingMode.HALF_UP));
    }
}
