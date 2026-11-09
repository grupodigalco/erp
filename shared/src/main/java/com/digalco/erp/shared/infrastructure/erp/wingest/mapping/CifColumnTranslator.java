package com.digalco.erp.shared.infrastructure.erp.wingest.mapping;

import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;
import com.digalco.erp.shared.domain.valueobjects.identity.VatNumber;

public final class CifColumnTranslator {

    private CifColumnTranslator() {
    }

    public static String toColumn(String vatValue, CountryCode countryCode) {
        return CountryCode.SPAIN.equals(countryCode) ? vatValue : countryCode.value() + vatValue;
    }

    // Read path (ADR-007 §3.7): the canonical constructor is the bypass — a
    // legacy malformed VAT must load verbatim, not fail. VatNumber.create
    // would throw on a null value.
    public static VatNumber toDomain(String cif, Country country) {
        CountryCode code = country.code();
        String vat = cif == null ? "" : cif;
        if (CountryCode.SPAIN.equals(code)) {
            return new VatNumber(code, vat);
        }
        String codeStr = code.value();
        if (vat.startsWith(codeStr)) {
            return new VatNumber(code, vat.substring(codeStr.length()));
        }
        return new VatNumber(code, vat);
    }
}
