package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.identification;

import com.digalco.erp.provider.domain.valueobjects.ProviderIdentification;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;
import com.digalco.erp.shared.domain.valueobjects.identity.VatNumber;

public final class ProviderCifColumnTranslator {

    public static final int CIF_MAX = 20;

    public static String toColumn(ProviderIdentification id) {
        String vat = id.vatNumber().value();
        CountryCode code = id.country().code();
        return CountryCode.SPAIN.equals(code) ? vat : code.value() + vat;
    }

    static VatNumber toDomain(String cif, Country country) {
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

    private ProviderCifColumnTranslator() {
    }
}
