package com.digalco.erp.shared.domain.valueobjects.name;


public record LegalName(String value) {

    public LegalName {
    }

    public static LegalName create(String value) {
        if (value == null || value.isBlank()) {
            throw new InvalidNameException("legalName");
        }
        return new LegalName(value);
    }
}
