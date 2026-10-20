package com.digalco.erp.shared.infrastructure.erp.wingest.identification;

import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;

public final class CountryCodeResolver {

    private CountryCodeResolver() {
    }

    public static CountryCode resolve(Integer tipivacl2, String cif) {
        if (tipivacl2 == null || tipivacl2 == 1 || tipivacl2 == 4) {
            return CountryCode.SPAIN;
        }
        if (cif == null || cif.length() < 2) {
            return CountryCode.SPAIN;
        }
        return new CountryCode(cif.substring(0, 2));
    }
}
