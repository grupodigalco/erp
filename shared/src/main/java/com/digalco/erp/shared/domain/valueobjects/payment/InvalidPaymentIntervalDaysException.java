package com.digalco.erp.shared.domain.valueobjects.payment;

import com.digalco.erp.shared.domain.exception.DomainException;

public final class InvalidPaymentIntervalDaysException extends DomainException {

    private final int value;

    public InvalidPaymentIntervalDaysException(int value) {
        super("Invalid payment interval days: " + value + " (must be in [1, 999])");
        this.value = value;
    }

    public int value() {
        return value;
    }
}
