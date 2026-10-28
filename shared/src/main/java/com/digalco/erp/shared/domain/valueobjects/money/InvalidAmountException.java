package com.digalco.erp.shared.domain.valueobjects.money;

import com.digalco.erp.shared.domain.exception.DomainException;

import java.math.BigDecimal;

public final class InvalidAmountException extends DomainException {

    private final BigDecimal value;

    private final String reason;

    public InvalidAmountException(BigDecimal value, String reason) {
        super("Invalid amount '" + value + "': " + reason);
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
