package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.identification;

import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;
import com.digalco.erp.shared.infrastructure.erp.wingest.identification.TipodniColumnCodes;

public final class TipodniColumnTranslator {

    public static int toColumn(IdentificationType identificationType) {
        return TipodniColumnCodes.codeOf(identificationType);
    }

    public static IdentificationType toDomain(Integer tipodni) {
        return TipodniColumnCodes.typeOf(tipodni);
    }

    private TipodniColumnTranslator() {
    }
}
