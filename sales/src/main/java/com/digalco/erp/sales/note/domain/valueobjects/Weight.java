package com.digalco.erp.sales.note.domain.valueobjects;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record Weight(BigDecimal value) {

    private static final int SCALE = 3;

    public Weight {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static Weight create(BigDecimal value) {
        if (value == null) {
            throw new InvalidSalesNoteValueException("weight", null, "must not be null");
        }
        if (value.signum() <= 0) {
            throw new InvalidSalesNoteValueException("weight", value.toPlainString(),
                    "must be greater than 0");
        }
        if (value.scale() > SCALE) {
            throw new InvalidSalesNoteValueException("weight", value.toPlainString(),
                    "more than 3 decimals");
        }
        return new Weight(value.setScale(SCALE, RoundingMode.HALF_UP));
    }
}
