package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.identification;

import com.digalco.erp.shared.domain.valueobjects.person.PersonType;

public final class PersonTypeColumnResolver {

    private static final String PARTICULAR_CODE = "PAR";
    private static final String LEGAL_DEFAULT_CODE = "EMPP";

    public static PersonType toDomain(String tipcli) {
        if (tipcli != null && PARTICULAR_CODE.equalsIgnoreCase(tipcli.trim())) {
            return PersonType.PHYSICAL;
        }
        return PersonType.LEGAL;
    }

    public static String toTipcli(PersonType personType) {
        return personType == PersonType.PHYSICAL ? PARTICULAR_CODE : LEGAL_DEFAULT_CODE;
    }

    private PersonTypeColumnResolver() {
    }
}
