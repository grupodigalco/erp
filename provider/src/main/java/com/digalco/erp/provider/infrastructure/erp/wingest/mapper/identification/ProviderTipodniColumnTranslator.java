package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.identification;

import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;

public final class ProviderTipodniColumnTranslator {

    private ProviderTipodniColumnTranslator() {
    }

    public static int toColumn(IdentificationType identificationType) {
        if (identificationType == null) {
            return 1;
        }
        return switch (identificationType) {
            case NIF_CIF_NIE -> 0;
            case NIF_IVA -> 1;
            case PASSPORT -> 2;
            case OFFICIAL_DOCUMENT -> 3;
            case RESIDENCE_CERTIFICATE -> 4;
            case OTHER_DOCUMENT -> 5;
            case NOT_CENSUSED -> 6;
        };
    }

    public static IdentificationType toDomain(Integer tipodni) {
        if (tipodni == null) {
            throw new IllegalStateException("Wingest tipodni is null — DDL declares NOT NULL, this is data corruption");
        }
        return switch (tipodni) {
            case 0 -> IdentificationType.NIF_CIF_NIE;
            case 1 -> IdentificationType.NIF_IVA;
            case 2 -> IdentificationType.PASSPORT;
            case 3 -> IdentificationType.OFFICIAL_DOCUMENT;
            case 4 -> IdentificationType.RESIDENCE_CERTIFICATE;
            case 5 -> IdentificationType.OTHER_DOCUMENT;
            case 6 -> IdentificationType.NOT_CENSUSED;
            default -> throw new IllegalStateException(
                    "Wingest tipodni=" + tipodni + " is out of range — expected 0..6 for IdentificationType");
        };
    }
}
