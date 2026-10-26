package com.digalco.erp.catalog.domain.valueobjects;

import com.digalco.erp.catalog.domain.exception.InvalidIntrastatCodeException;

import java.util.regex.Pattern;

public record IntrastatCode(String value) {

    public static final String NO_CUSTOMS = "1";
    public static final String NOT_APPLICABLE = "2";

    private static final Pattern EIGHT_DIGITS = Pattern.compile("^\\d{8}$");

    public IntrastatCode {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static IntrastatCode create(String value) {
        if (value == null || value.isBlank()) {
            return new IntrastatCode(NO_CUSTOMS);
        }
        if (NO_CUSTOMS.equals(value) || NOT_APPLICABLE.equals(value) || EIGHT_DIGITS.matcher(value).matches()) {
            return new IntrastatCode(value);
        }
        throw new InvalidIntrastatCodeException(value, "must be '1', '2' or eight digits");
    }
}
