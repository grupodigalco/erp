package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.customer.domain.exception.InvalidCustomerException;
import com.digalco.erp.shared.domain.valueobjects.payment.NumberOfPayments;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentIntervalDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethodName;

public record CustomerPaymentMethod(
        PaymentMethodName paymentMethod,
        PaymentDays paymentDays,
        PaymentIntervalDays intervalDays,
        NumberOfPayments numberOfPayments) {

    public CustomerPaymentMethod {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static CustomerPaymentMethod create(
            PaymentMethodName paymentMethod,
            PaymentDays paymentDays,
            PaymentIntervalDays intervalDays,
            NumberOfPayments numberOfPayments) {
        require(paymentMethod, "paymentMethod");
        return new CustomerPaymentMethod(paymentMethod, paymentDays, intervalDays, numberOfPayments);
    }

    private static <T> T require(T value, String fieldName) {
        if (value == null) {
            throw new InvalidCustomerException(fieldName);
        }
        return value;
    }
}
