package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.identification;

import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;

public final class ProviderVatRegimeColumnTranslator {

    private ProviderVatRegimeColumnTranslator() {
    }

    public static String toColumn(VatRegime vatRegime) {
        if (vatRegime == null) {
            return "M";
        }
        return switch (vatRegime.code()) {
            case "C6", "R2", "S6", "V5" -> "D";
            case "R3", "R4", "R5", "R6", "R8", "R9",
                 "S2", "S7", "S8", "S9",
                 "SB", "SC", "SD",
                 "V2" -> "E";
            default -> "M";
        };
    }

    public static VatRegime toDomain(String regiva) {
        if (regiva == null || regiva.isEmpty()) {
            return null;
        }
        if (!regiva.matches("[A-Z0-9]{2}")) {
            return null;
        }
        return new VatRegime(regiva);
    }
}
