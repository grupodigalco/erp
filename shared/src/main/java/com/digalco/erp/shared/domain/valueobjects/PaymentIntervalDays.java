package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidPaymentIntervalDaysException;

public record PaymentIntervalDays(int value) {

    private static final int MIN_DAYS = 1;
    private static final int MAX_DAYS = 999;

    public PaymentIntervalDays {
    }

    public static PaymentIntervalDays create(int value) {
        if (value < MIN_DAYS || value > MAX_DAYS) {
            throw new InvalidPaymentIntervalDaysException(value);
        }
        return new PaymentIntervalDays(value);
    }
}
