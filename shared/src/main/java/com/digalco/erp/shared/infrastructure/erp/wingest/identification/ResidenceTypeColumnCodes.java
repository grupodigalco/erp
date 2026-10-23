package com.digalco.erp.shared.infrastructure.erp.wingest.identification;

import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;

public final class ResidenceTypeColumnCodes {

    public static final int SPAIN_CODE = 1;
    public static final int EU_CODE = 2;
    public static final int NON_EU_CODE = 3;
    public static final int CANARY_ISLANDS_CODE = 4;

    private ResidenceTypeColumnCodes() {
    }

    public static int codeOf(ResidenceType residenceType) {
        if (residenceType == null) {
            return SPAIN_CODE;
        }
        return switch (residenceType) {
            case SPAIN -> SPAIN_CODE;
            case EU -> EU_CODE;
            case NON_EU -> NON_EU_CODE;
            case CANARY_ISLANDS -> CANARY_ISLANDS_CODE;
        };
    }

    public static ResidenceType typeOf(Integer tipivacl2) {
        if (tipivacl2 == null) {
            return ResidenceType.SPAIN;
        }
        return switch (tipivacl2) {
            case SPAIN_CODE -> ResidenceType.SPAIN;
            case EU_CODE -> ResidenceType.EU;
            case NON_EU_CODE -> ResidenceType.NON_EU;
            case CANARY_ISLANDS_CODE -> ResidenceType.CANARY_ISLANDS;
            default -> ResidenceType.SPAIN;
        };
    }

    public static boolean isSpanishResidence(Integer tipivacl2) {
        if (tipivacl2 == null) {
            return false;
        }
        int code = tipivacl2;
        return code == SPAIN_CODE || code == CANARY_ISLANDS_CODE;
    }
}
