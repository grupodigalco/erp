package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.identification;

import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;
import com.digalco.erp.shared.infrastructure.erp.wingest.identification.ResidenceTypeColumnCodes;

public final class ResidenceTypeColumnTranslator {

    static int toColumn(ResidenceType residenceType) {
        return ResidenceTypeColumnCodes.codeOf(residenceType);
    }

    static ResidenceType toDomain(Integer tipivacl2) {
        return ResidenceTypeColumnCodes.typeOf(tipivacl2);
    }

    private ResidenceTypeColumnTranslator() {
    }
}
