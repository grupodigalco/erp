package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.customer.domain.exception.InvalidCreditRiskException;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record CreditRisk(BigDecimal amount) {

    private static final int SCALE = 2;

    public static CreditRisk of(BigDecimal amount) {
        if (amount == null) {
            return null;
        }
        if (amount.signum() < 0) {
            throw new InvalidCreditRiskException(amount, "negative");
        }
        if (amount.scale() > SCALE) {
            throw new InvalidCreditRiskException(amount, "scale");
        }
        return new CreditRisk(amount.setScale(SCALE, RoundingMode.HALF_UP));
    }
}