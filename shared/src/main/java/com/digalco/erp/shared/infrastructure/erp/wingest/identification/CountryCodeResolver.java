package com.digalco.erp.shared.infrastructure.erp.wingest.identification;

import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;

import java.util.regex.Pattern;

public final class CountryCodeResolver {

    private static final Pattern ALPHA_2_PREFIX = Pattern.compile("[A-Za-z]{" + CountryCode.LENGTH + "}");

    private CountryCodeResolver() {
    }

    public static CountryCode resolve(Integer tipivacl2, String cif) {
        if (tipivacl2 == null || ResidenceTypeColumnCodes.isSpanishResidence(tipivacl2)) {
            return CountryCode.SPAIN;
        }
        if (cif == null || cif.length() < CountryCode.LENGTH) {
            return CountryCode.SPAIN;
        }
        String prefix = cif.substring(0, CountryCode.LENGTH);
        // A CIF whose first two characters are not ASCII letters carries no alpha-2 prefix: fall back to the default country (ES).
        if (!ALPHA_2_PREFIX.matcher(prefix).matches()) {
            return CountryCode.SPAIN;
        }
        return CountryCode.create(prefix);
    }
}
