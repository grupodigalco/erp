package com.digalco.erp.shared.domain.valueobjects.address;

public record StreetType(String value) {

    public static StreetType create(String value) {
        return value == null ? null : new StreetType(value);
    }
}