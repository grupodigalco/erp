package com.digalco.erp.shared.domain.valueobjects.payment;

import com.digalco.erp.shared.domain.valueobjects.name.InvalidNameException;

public record PaymentMethodName(String value) {

    public static PaymentMethodName create(String value) {
        if (value == null) {
            return null;
        }
        if (value.isBlank()) {
            throw new InvalidNameException("paymentMethod");
        }
        return new PaymentMethodName(value);
    }
}
