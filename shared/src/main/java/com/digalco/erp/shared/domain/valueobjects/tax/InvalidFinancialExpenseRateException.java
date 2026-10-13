package com.digalco.erp.shared.domain.valueobjects.tax;

import com.digalco.erp.shared.domain.exception.DomainException;

import java.math.BigDecimal;

public final class InvalidFinancialExpenseRateException extends DomainException {

    private final BigDecimal value;
    private final String reason;

    public InvalidFinancialExpenseRateException(BigDecimal value, String reason) {
        super("Invalid financial expense rate: " + reason + " (" + value + ")");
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