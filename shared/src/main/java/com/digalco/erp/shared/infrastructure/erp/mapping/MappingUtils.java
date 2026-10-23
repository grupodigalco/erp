package com.digalco.erp.shared.infrastructure.erp.mapping;

import java.util.function.Function;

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

    public static String nullIfBlank(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value;
    }

    // Absence is null, never a value object holding "". The factory is the VO's
    // validated create(...): it is only invoked for a present value, because
    // create(null) would throw for the name-shaped VOs.
    public static <T> T valueObjectOrNull(String rawValue, Function<String, T> factory) {
        String value = nullIfBlank(rawValue);
        return value == null ? null : factory.apply(value);
    }
}
