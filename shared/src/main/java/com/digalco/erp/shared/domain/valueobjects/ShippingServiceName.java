package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidNameException;

public record ShippingServiceName(String value) {

    public static ShippingServiceName create(String value) {
        if (value == null) {
            return null;
        }
        if (value.isBlank()) {
            throw new InvalidNameException("shippingService");
        }
        return new ShippingServiceName(value);
    }
}
