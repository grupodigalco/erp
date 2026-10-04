package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidWithholdingRateException;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record WithholdingRate(BigDecimal value) {

    private static final BigDecimal MIN = BigDecimal.ZERO;
    private static final BigDecimal MAX = new BigDecimal("100.00");
    private static final int SCALE = 2;

    public static WithholdingRate of(BigDecimal value) {
        if (value == null) {
            return null;
        }
        if (value.signum() < 0) {
            throw new InvalidWithholdingRateException(value, "negative");
        }
        if (value.compareTo(MAX) > 0) {
            throw new InvalidWithholdingRateException(value, "above 100");
        }
        if (value.scale() > SCALE) {
            throw new InvalidWithholdingRateException(value, "more than 2 decimals");
        }
        return new WithholdingRate(value.setScale(SCALE, RoundingMode.HALF_UP));
    }
}