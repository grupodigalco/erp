package com.digalco.erp.shared.infrastructure.erp.wingest.tax;

import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;

import java.util.Set;

public final class VatRegimeColumnTranslator {

    // This class is the only place that knows the physical columns REGIVA and
    // TIPIVACLI (customer) / TIPIVA (provider) of a party's VAT regime.
    private static final String VAT_TYPE_DOMESTIC = "D";
    private static final String VAT_TYPE_EXEMPT = "E";
    private static final String VAT_TYPE_DEFAULT = "M";

    private static final Set<String> DOMESTIC_CODES = Set.of("C6", "R2", "S6", "V5");
    private static final Set<String> EXEMPT_CODES = Set.of(
            "R3", "R4", "R5", "R6", "R8", "R9",
            "S2", "S7", "S8", "S9",
            "SB", "SC", "SD",
            "V2");

    private VatRegimeColumnTranslator() {
    }

    public static String toVatTypeColumn(VatRegime vatRegime) {
        if (vatRegime == null) {
            return VAT_TYPE_DEFAULT;
        }
        String code = vatRegime.code();
        if (DOMESTIC_CODES.contains(code)) {
            return VAT_TYPE_DOMESTIC;
        }
        if (EXEMPT_CODES.contains(code)) {
            return VAT_TYPE_EXEMPT;
        }
        return VAT_TYPE_DEFAULT;
    }

    // The REGIVA column keeps the regime code verbatim. It is NOT NULL in Wingest with an
    // empty default, so an absent regime is the empty string; the callers that must not
    // overwrite a persisted regime keep their own guard.
    public static String toRegivaColumn(VatRegime vatRegime) {
        if (vatRegime == null) {
            return "";
        }
        return vatRegime.code();
    }

    // Tolerant read path: an unusable code degrades to "absent" instead of failing (ADR-007).
    public static VatRegime toDomain(String regiva) {
        return VatRegime.findByCode(regiva).orElse(null);
    }
}
