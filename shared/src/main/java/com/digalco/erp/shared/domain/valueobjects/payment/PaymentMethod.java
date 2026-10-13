package com.digalco.erp.shared.domain.valueobjects.payment;

import com.digalco.erp.shared.domain.exception.InvalidPaymentMethodException;

public record PaymentMethod(
        PaymentMethodName paymentMethod,
        PaymentDays paymentDays,
        PaymentIntervalDays intervalDays,
        NumberOfPayments numberOfPayments) {

    public PaymentMethod {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static PaymentMethod create(
            PaymentMethodName paymentMethod,
            PaymentDays paymentDays,
            PaymentIntervalDays intervalDays,
            NumberOfPayments numberOfPayments) {
        require(paymentMethod, "paymentMethod");
        return new PaymentMethod(paymentMethod, paymentDays, intervalDays, numberOfPayments);
    }

    private static <T> T require(T value, String fieldName) {
        if (value == null) {
            throw new InvalidPaymentMethodException(fieldName);
        }
        return value;
    }
}
