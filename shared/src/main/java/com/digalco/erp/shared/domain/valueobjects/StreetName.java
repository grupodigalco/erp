package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidNameException;

public record StreetName(String value) {

    public StreetName {
    }

    public static StreetName create(String value) {
        if (value == null || value.isBlank()) {
            throw new InvalidNameException("streetName");
        }
        return new StreetName(value);
    }
}
