package com.digalco.erp.shared.domain.valueobjects.address;

import com.digalco.erp.shared.domain.valueobjects.name.InvalidNameException;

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
