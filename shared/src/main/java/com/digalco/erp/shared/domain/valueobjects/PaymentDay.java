package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidPaymentDayException;

public record PaymentDay(int value) {

    private static final int MIN_DAY = 1;
    private static final int MAX_DAY = 31;

    public PaymentDay {
    }

    public static PaymentDay of(int value) {
        if (value < MIN_DAY || value > MAX_DAY) {
            throw new InvalidPaymentDayException(value);
        }
        return new PaymentDay(value);
    }
}