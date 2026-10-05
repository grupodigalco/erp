package com.digalco.erp.shared.domain.valueobjects.address;

import com.digalco.erp.shared.domain.valueobjects.name.InvalidNameException;

public record PostalCode(String value) {

    public PostalCode {
    }

    public static PostalCode create(String value) {
        if (value == null || value.isBlank()) {
            throw new InvalidNameException("postalCode");
        }
        return new PostalCode(value);
    }
}
