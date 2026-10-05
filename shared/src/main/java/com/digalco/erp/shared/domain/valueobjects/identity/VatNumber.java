package com.digalco.erp.shared.domain.valueobjects.identity;

import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;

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