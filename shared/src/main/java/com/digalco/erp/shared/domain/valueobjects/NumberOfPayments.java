package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidNumberOfPaymentsException;

public record NumberOfPayments(int value) {

    private static final int MIN = 1;
    private static final int MAX = 999;

    public NumberOfPayments {
    }

    public static NumberOfPayments create(int value) {
        if (value < MIN || value > MAX) {
            throw new InvalidNumberOfPaymentsException(value);
        }
        return new NumberOfPayments(value);
    }
}
