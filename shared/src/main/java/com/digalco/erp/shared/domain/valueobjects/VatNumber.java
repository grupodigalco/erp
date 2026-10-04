package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidVatNumberException;

public record VatNumber(CountryCode code, String value) {

    public VatNumber {
    }

    public static VatNumber create(CountryCode code, String value) {
        if (code == null || value == null) {
            throw new InvalidVatNumberException();
        }
        return new VatNumber(code, value);
    }
}