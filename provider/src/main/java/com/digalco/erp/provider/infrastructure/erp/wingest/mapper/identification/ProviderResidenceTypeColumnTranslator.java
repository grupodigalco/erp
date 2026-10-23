package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.identification;

import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;
import com.digalco.erp.shared.infrastructure.erp.wingest.identification.ResidenceTypeColumnCodes;

public final class ProviderResidenceTypeColumnTranslator {

    private ProviderResidenceTypeColumnTranslator() {
    }

    public static int toColumn(ResidenceType residenceType) {
        return ResidenceTypeColumnCodes.codeOf(residenceType);
    }

    public static ResidenceType toDomain(Integer tipivacl2) {
        return ResidenceTypeColumnCodes.typeOf(tipivacl2);
    }
}
