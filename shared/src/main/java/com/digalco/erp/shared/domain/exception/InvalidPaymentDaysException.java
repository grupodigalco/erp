package com.digalco.erp.shared.domain.exception;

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
