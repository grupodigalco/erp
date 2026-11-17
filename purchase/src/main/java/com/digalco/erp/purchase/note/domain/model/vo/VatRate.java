package com.digalco.erp.purchase.note.domain.model.vo;

import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteValueException;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record VatRate(BigDecimal value) {

    private static final int SCALE = 2;

    private static final BigDecimal MAX = new BigDecimal("100.00");

    public VatRate {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static VatRate zero() {
        return new VatRate(BigDecimal.ZERO.setScale(SCALE, RoundingMode.HALF_UP));
    }

    public static VatRate create(BigDecimal value) {
        if (value == null) {
            throw new InvalidPurchaseNoteValueException("vatRate", null, "must not be null");
        }
        if (value.signum() < 0) {
            throw new InvalidPurchaseNoteValueException("vatRate", value.toPlainString(), "negative");
        }
        if (value.compareTo(MAX) > 0) {
            throw new InvalidPurchaseNoteValueException("vatRate", value.toPlainString(), "above 100");
        }
        if (value.scale() > SCALE) {
            throw new InvalidPurchaseNoteValueException("vatRate", value.toPlainString(),
                    "more than 2 decimals");
        }
        return new VatRate(value.setScale(SCALE, RoundingMode.HALF_UP));
    }
}
