package com.digalco.erp.shared.domain.valueobjects.tax;

import com.digalco.erp.shared.domain.exception.DomainException;

import java.math.BigDecimal;

public final class InvalidWithholdingRateException extends DomainException {

    private final BigDecimal value;
    private final String reason;

    public InvalidWithholdingRateException(BigDecimal value, String reason) {
        super("Invalid withholding rate '" + value + "': " + reason);
        this.value = value;
        this.reason = reason;
    }

    public BigDecimal value() {
        return value;
    }

    public String reason() {
        return reason;
    }
}