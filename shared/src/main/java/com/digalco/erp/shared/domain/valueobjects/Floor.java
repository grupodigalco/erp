package com.digalco.erp.shared.domain.valueobjects;

public record Floor(String value) {

    public static Floor create(String value) {
        return value == null ? null : new Floor(value);
    }
}