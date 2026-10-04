package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidEmailException;

import java.util.regex.Pattern;

public record Email(String value) {

    private static final Pattern PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    public Email {
    }

    public static Email create(String value) {
        if (value == null) {
            throw new InvalidEmailException(null, "null");
        }
        if (value.isBlank()) {
            throw new InvalidEmailException(value, "blank");
        }
        if (!PATTERN.matcher(value).matches()) {
            throw new InvalidEmailException(value, "format");
        }
        return new Email(value);
    }
}