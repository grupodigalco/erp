package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.identification;

import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;

public final class ResidenceTypeColumnTranslator {

    static int toColumn(ResidenceType residenceType) {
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

    static ResidenceType toDomain(Integer tipivacl2) {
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

    private ResidenceTypeColumnTranslator() {
    }
}