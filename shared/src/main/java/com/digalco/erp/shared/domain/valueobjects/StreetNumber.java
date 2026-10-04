package com.digalco.erp.shared.domain.valueobjects;

public record StreetNumber(String value) {

    public static StreetNumber create(String value) {
        return value == null ? null : new StreetNumber(value);
    }
}