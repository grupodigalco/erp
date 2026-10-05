package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.identification;

import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.identity.VatNumber;

public final class CifColumnTranslator {

    public static final int CIF_MAX = 20;

    private static final String SPAIN_CODE = "ES"; // duplicated literal — see design.md §6 #1 and ADR-009 §3.2

    public static String toColumn(CustomerIdentification id) {
        String vat = id.vatNumber().value();
        String code = id.country().code().value();
        return SPAIN_CODE.equals(code) ? vat : code + vat;
    }

    static VatNumber toDomain(String cif, Country country) {
        String code = country.code().value();
        String vat = cif == null ? "" : cif;
        if (SPAIN_CODE.equals(code)) {
            return new VatNumber(country.code(), vat);
        }
        if (vat.startsWith(code)) {
            return new VatNumber(country.code(), vat.substring(code.length()));
        }
        return new VatNumber(country.code(), vat);
    }

    private CifColumnTranslator() {
    }
}