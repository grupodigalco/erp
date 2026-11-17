package com.digalco.erp.purchase.note.domain.model.vo;

import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteValueException;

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
            throw new InvalidPurchaseNoteValueException("weight", null, "must not be null");
        }
        if (kilograms.signum() < 0) {
            throw new InvalidPurchaseNoteValueException("weight", kilograms.toPlainString(),
                    "must not be negative");
        }
        if (kilograms.scale() > SCALE) {
            throw new InvalidPurchaseNoteValueException("weight", kilograms.toPlainString(),
                    "more than 3 decimals");
        }
        return new Weight(kilograms.setScale(SCALE, RoundingMode.HALF_UP));
    }
}
