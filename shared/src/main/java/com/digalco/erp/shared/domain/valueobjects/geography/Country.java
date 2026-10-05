package com.digalco.erp.shared.domain.valueobjects.geography;

import com.digalco.erp.shared.domain.valueobjects.name.InvalidNameException;

public record Country(CountryCode code, String name) {

    public Country {
    }

    public static Country create(String code, String name) {
        return create(CountryCode.create(code), name);
    }

    public static Country create(CountryCode code, String name) {
        if (name == null || name.isBlank()) {
            throw new InvalidNameException("country.name");
        }
        return new Country(code, name);
    }
}