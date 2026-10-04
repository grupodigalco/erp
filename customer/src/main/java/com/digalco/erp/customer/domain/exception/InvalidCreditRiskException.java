package com.digalco.erp.customer.domain.exception;

import com.digalco.erp.shared.domain.exception.DomainException;

import java.math.BigDecimal;

public final class InvalidCreditRiskException extends DomainException {

    private final BigDecimal value;
    private final String reason;

    public InvalidCreditRiskException(BigDecimal value, String reason) {
        super("Invalid credit risk '" + value + "': " + reason);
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
