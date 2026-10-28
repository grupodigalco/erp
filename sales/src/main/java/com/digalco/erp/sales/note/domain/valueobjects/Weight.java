package com.digalco.erp.sales.note.domain.valueobjects;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record Weight(BigDecimal kilograms) {

    private static final int SCALE = 3;

    public static final Weight ZERO = new Weight(new BigDecimal("0.000"));

    public Weight {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static Weight create(BigDecimal kilograms) {
        if (kilograms == null) {
            throw new InvalidSalesNoteValueException("weight", null, "must not be null");
        }
        if (kilograms.signum() < 0) {
            throw new InvalidSalesNoteValueException("weight", kilograms.toPlainString(),
                    "must not be negative");
        }
        if (kilograms.scale() > SCALE) {
            throw new InvalidSalesNoteValueException("weight", kilograms.toPlainString(),
                    "more than 3 decimals");
        }
        return new Weight(kilograms.setScale(SCALE, RoundingMode.HALF_UP));
    }
}
