package com.digalco.erp.shared.domain.valueobjects.address;

public record Floor(String value) {

    public static Floor create(String value) {
        return value == null ? null : new Floor(value);
    }
}