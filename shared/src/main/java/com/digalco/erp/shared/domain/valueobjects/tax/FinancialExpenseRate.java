package com.digalco.erp.shared.domain.valueobjects.tax;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record FinancialExpenseRate(BigDecimal value) {

    private static final BigDecimal MIN = BigDecimal.ZERO;
    private static final BigDecimal MAX = new BigDecimal("100.00");
    private static final int SCALE = 2;

    public FinancialExpenseRate {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static FinancialExpenseRate of(BigDecimal value) {
        if (value == null) {
            return null;
        }
        if (value.signum() < 0) {
            throw new InvalidFinancialExpenseRateException(value, "negative");
        }
        if (value.compareTo(MAX) > 0) {
            throw new InvalidFinancialExpenseRateException(value, "above 100");
        }
        if (value.scale() > SCALE) {
            throw new InvalidFinancialExpenseRateException(value, "more than 2 decimals");
        }
        return new FinancialExpenseRate(value.setScale(SCALE, RoundingMode.HALF_UP));
    }
}