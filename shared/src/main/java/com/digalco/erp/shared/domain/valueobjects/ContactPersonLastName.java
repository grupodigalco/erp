package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidNameException;

public record ContactPersonLastName(String value) {

    public ContactPersonLastName {
    }

    public static ContactPersonLastName create(String value) {
        if (value == null) {
            throw new InvalidNameException("contactPersonLastName");
        }
        return new ContactPersonLastName(value);
    }
}
