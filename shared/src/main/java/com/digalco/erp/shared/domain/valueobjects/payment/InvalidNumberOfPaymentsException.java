package com.digalco.erp.shared.domain.valueobjects.payment;

import com.digalco.erp.shared.domain.exception.DomainException;

public final class InvalidNumberOfPaymentsException extends DomainException {

    private final int value;

    public InvalidNumberOfPaymentsException(int value) {
        super("Invalid number of payments: " + value + " (must be in [1, 999])");
        this.value = value;
    }

    public int value() {
        return value;
    }
}
