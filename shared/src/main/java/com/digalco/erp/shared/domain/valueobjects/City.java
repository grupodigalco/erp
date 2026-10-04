package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidNameException;

public record City(String value) {

    public City {
    }

    public static City create(String value) {
        if (value == null || value.isBlank()) {
            throw new InvalidNameException("city");
        }
        return new City(value);
    }
}
