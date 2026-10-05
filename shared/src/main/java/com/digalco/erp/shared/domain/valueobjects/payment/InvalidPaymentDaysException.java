package com.digalco.erp.shared.domain.valueobjects.payment;

import com.digalco.erp.shared.domain.exception.DomainException;

public final class InvalidPaymentDaysException extends DomainException {

    private final String reason;

    public InvalidPaymentDaysException(String reason) {
        super("Invalid payment days: " + reason);
        this.reason = reason;
    }

    public String reason() {
        return reason;
    }
}
