package com.digalco.erp.provider.infrastructure.erp.wingest.mapper;

import com.digalco.erp.provider.domain.valueobjects.ProviderIdentification;

public final class ProviderColumnResolvers {

    // Cap mirrors @Column(length=20) on ProviderEntityIdentification.cif.
    // Re-exported from ProviderCifColumnTranslator.CIF_MAX so the future
    // WingestCifValidator (cross-module guard) reads a single source of
    // truth. Do NOT change the literal here — change the translator.
    public static final int CIF_MAX =
            com.digalco.erp.provider.infrastructure.erp.wingest.mapper.identification.ProviderCifColumnTranslator.CIF_MAX;

    private ProviderColumnResolvers() {
    }

    public static String resolveCif(ProviderIdentification id) {
        return com.digalco.erp.provider.infrastructure.erp.wingest.mapper.identification.ProviderCifColumnTranslator.toColumn(id);
    }
}
