package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidPhonePrefixException;

import java.util.regex.Pattern;

public record PhonePrefix(String value) {

    private static final Pattern PATTERN = Pattern.compile("^\\+\\d{1,4}$");

    public PhonePrefix {
    }

    public static PhonePrefix create(String value) {
        if (value == null) {
            throw new InvalidPhonePrefixException(null, "must not be null");
        }
        String trimmed = value.trim();
        if (!PATTERN.matcher(trimmed).matches()) {
            throw new InvalidPhonePrefixException(value,
                    "must match +<1-4 digits> (e.g. '+34', '+351')");
        }
        return new PhonePrefix(trimmed);
    }
}