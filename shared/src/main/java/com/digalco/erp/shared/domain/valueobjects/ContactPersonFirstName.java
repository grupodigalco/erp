package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidNameException;

public record ContactPersonFirstName(String value) {

    public ContactPersonFirstName {
    }

    public static ContactPersonFirstName create(String value) {
        if (value == null || value.isBlank()) {
            throw new InvalidNameException("contactPersonFirstName");
        }
        return new ContactPersonFirstName(value);
    }
}
