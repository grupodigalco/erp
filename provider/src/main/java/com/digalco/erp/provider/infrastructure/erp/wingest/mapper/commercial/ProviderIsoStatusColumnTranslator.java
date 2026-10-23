package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.commercial;

import com.digalco.erp.provider.domain.valueobjects.IsoStatus;

public final class ProviderIsoStatusColumnTranslator {

    public static final int NONE_CODE = 0;
    public static final int CERTIFICATE_APPROVED_CODE = 1;
    public static final int HISTORY_APPROVED_CODE = 2;
    public static final int TRIAL_APPROVED_CODE = 3;
    public static final int REJECTED_APPROVED_CODE = 4;
    public static final int REJECTED_CODE = 5;

    private ProviderIsoStatusColumnTranslator() {
    }

    public static String toColumn(IsoStatus isoStatus) {
        return String.valueOf(codeOf(isoStatus));
    }

    public static IsoStatus toDomain(String estiso) {
        if (estiso == null || estiso.isBlank()) {
            throw new IllegalStateException(
                    "Wingest estiso is null/blank — DDL declares NOT NULL, this is data corruption");
        }
        int code;
        try {
            code = Integer.parseInt(estiso.trim());
        } catch (NumberFormatException ex) {
            throw new IllegalStateException(
                    "Wingest estiso='" + estiso + "' is not a valid ESTISO code", ex);
        }
        return switch (code) {
            case NONE_CODE -> IsoStatus.NONE;
            case CERTIFICATE_APPROVED_CODE -> IsoStatus.CERTIFICATE_APPROVED;
            case HISTORY_APPROVED_CODE -> IsoStatus.HISTORY_APPROVED;
            case TRIAL_APPROVED_CODE -> IsoStatus.TRIAL_APPROVED;
            case REJECTED_APPROVED_CODE -> IsoStatus.REJECTED_APPROVED;
            case REJECTED_CODE -> IsoStatus.REJECTED;
            default -> throw new IllegalStateException(
                    "Wingest estiso=" + estiso + " is out of range — expected 0..5 for IsoStatus");
        };
    }

    private static int codeOf(IsoStatus isoStatus) {
        return switch (isoStatus) {
            case NONE -> NONE_CODE;
            case CERTIFICATE_APPROVED -> CERTIFICATE_APPROVED_CODE;
            case HISTORY_APPROVED -> HISTORY_APPROVED_CODE;
            case TRIAL_APPROVED -> TRIAL_APPROVED_CODE;
            case REJECTED_APPROVED -> REJECTED_APPROVED_CODE;
            case REJECTED -> REJECTED_CODE;
        };
    }
}
