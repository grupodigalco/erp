package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.customer.domain.exception.InvalidCreditRiskException;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record CreditRisk(BigDecimal amount) {

    private static final int SCALE = 2;

    public CreditRisk {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static CreditRisk create(BigDecimal amount) {
        // A null credit risk is plain absence: the Datom payload may omit it.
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

    // Equality is numeric (scale-insensitive) because the bypass path may carry a BigDecimal
    // with a different scale than the one the factory normalises to.
    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof CreditRisk creditRisk)) {
            return false;
        }
        if (amount == null || creditRisk.amount == null) {
            return amount == null && creditRisk.amount == null;
        }
        return amount.compareTo(creditRisk.amount) == 0;
    }

    @Override
    public int hashCode() {
        return amount == null ? 0 : amount.stripTrailingZeros().hashCode();
    }
}
