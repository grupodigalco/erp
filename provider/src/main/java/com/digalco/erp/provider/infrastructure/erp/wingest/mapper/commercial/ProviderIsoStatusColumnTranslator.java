package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.commercial;

import com.digalco.erp.provider.domain.valueobjects.IsoStatus;

public final class ProviderIsoStatusColumnTranslator {

    private ProviderIsoStatusColumnTranslator() {
    }

    public static String toColumn(IsoStatus isoStatus) {
        return String.valueOf(isoStatus.ordinal());
    }

    public static IsoStatus toDomain(String estiso) {
        if (estiso == null || estiso.isBlank()) {
            throw new IllegalStateException(
                    "Wingest estiso is null/blank — DDL declares NOT NULL, this is data corruption");
        }
        int ordinal;
        try {
            ordinal = Integer.parseInt(estiso.trim());
        } catch (NumberFormatException ex) {
            throw new IllegalStateException(
                    "Wingest estiso='" + estiso + "' is not a numeric ordinal", ex);
        }
        IsoStatus[] values = IsoStatus.values();
        if (ordinal < 0 || ordinal >= values.length) {
            throw new IllegalStateException(
                    "Wingest estiso=" + estiso + " is out of range — expected 0.." + (values.length - 1)
                            + " for IsoStatus");
        }
        return values[ordinal];
    }
}
