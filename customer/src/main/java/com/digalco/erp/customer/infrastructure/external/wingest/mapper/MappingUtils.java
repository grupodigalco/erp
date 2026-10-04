package com.digalco.erp.customer.infrastructure.external.wingest.mapper;

public final class MappingUtils {

    private MappingUtils() {
    }

    public static String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        if (value.length() <= max) {
            return value;
        }
        return value.substring(0, max);
    }

    public static String nz(String s) {
        return s == null ? "" : s;
    }
}