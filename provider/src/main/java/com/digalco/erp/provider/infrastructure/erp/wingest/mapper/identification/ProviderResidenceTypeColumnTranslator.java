package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.identification;

import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;

public final class ProviderResidenceTypeColumnTranslator {

    private ProviderResidenceTypeColumnTranslator() {
    }

    public static int toColumn(ResidenceType residenceType) {
        if (residenceType == null) {
            return 1;
        }
        return switch (residenceType) {
            case SPAIN -> 1;
            case EU -> 2;
            case NON_EU -> 3;
            case CANARY_ISLANDS -> 4;
        };
    }

    public static ResidenceType toDomain(Integer tipivacl2) {
        if (tipivacl2 == null) {
            return ResidenceType.SPAIN;
        }
        return switch (tipivacl2) {
            case 1 -> ResidenceType.SPAIN;
            case 2 -> ResidenceType.EU;
            case 3 -> ResidenceType.NON_EU;
            case 4 -> ResidenceType.CANARY_ISLANDS;
            default -> ResidenceType.SPAIN;
        };
    }
}
