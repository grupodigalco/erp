package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.valueobjects.name.InvalidNameException;

public record CustomerTypeName(String value) {

    public static CustomerTypeName create(String value) {
        if (value == null) {
            return null;
        }
        if (value.isBlank()) {
            throw new InvalidNameException("customerType");
        }
        return new CustomerTypeName(value);
    }
}