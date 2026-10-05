package com.digalco.erp.shared.domain.valueobjects.address;

public record StreetNumber(String value) {

    public static StreetNumber create(String value) {
        return value == null ? null : new StreetNumber(value);
    }
}