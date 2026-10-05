package com.digalco.erp.shared.domain.valueobjects.payment;

import com.digalco.erp.shared.domain.exception.DomainException;

public final class InvalidPaymentDayException extends DomainException {

    private final int value;

    public InvalidPaymentDayException(int value) {
        super("Invalid payment day: " + value + " (must be in [1, 31])");
        this.value = value;
    }

    public int value() {
        return value;
    }
}
