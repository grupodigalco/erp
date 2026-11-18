package com.digalco.erp.shared.domain.valueobjects.name;


public record ContactPersonLastName(String value) {

    public ContactPersonLastName {
    }

    public static ContactPersonLastName create(String value) {
        if (value == null || value.isBlank()) {
            throw new InvalidNameException("contactPersonLastName");
        }
        return new ContactPersonLastName(value);
    }
}
