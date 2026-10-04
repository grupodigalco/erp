package com.digalco.erp.shared.domain.valueobjects;

public record Apartment(String value) {

    public static Apartment create(String value) {
        return value == null ? null : new Apartment(value);
    }
}