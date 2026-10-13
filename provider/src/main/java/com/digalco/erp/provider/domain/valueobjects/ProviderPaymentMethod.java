package com.digalco.erp.provider.domain.valueobjects;

import com.digalco.erp.provider.domain.exception.InvalidProviderException;
import com.digalco.erp.shared.domain.valueobjects.payment.NumberOfPayments;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentIntervalDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethodName;

public record ProviderPaymentMethod(
        PaymentMethodName paymentMethod,
        PaymentDays paymentDays,
        PaymentIntervalDays intervalDays,
        NumberOfPayments numberOfPayments) {

    public ProviderPaymentMethod {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static ProviderPaymentMethod create(
            PaymentMethodName paymentMethod,
            PaymentDays paymentDays,
            PaymentIntervalDays intervalDays,
            NumberOfPayments numberOfPayments) {
        require(paymentMethod, "paymentMethod");
        return new ProviderPaymentMethod(paymentMethod, paymentDays, intervalDays, numberOfPayments);
    }

    private static <T> T require(T value, String fieldName) {
        if (value == null) {
            throw new InvalidProviderException(fieldName);
        }
        return value;
    }
}