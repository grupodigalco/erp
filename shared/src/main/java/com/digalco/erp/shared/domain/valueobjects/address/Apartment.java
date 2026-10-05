package com.digalco.erp.shared.domain.valueobjects.address;

public record Apartment(String value) {

    public static Apartment create(String value) {
        return value == null ? null : new Apartment(value);
    }
}