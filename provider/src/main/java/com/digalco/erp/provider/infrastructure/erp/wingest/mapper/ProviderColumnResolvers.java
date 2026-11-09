package com.digalco.erp.provider.infrastructure.erp.wingest.mapper;

import com.digalco.erp.provider.domain.valueobjects.ProviderIdentification;
import com.digalco.erp.shared.infrastructure.erp.wingest.mapping.CifColumnTranslator;

public final class ProviderColumnResolvers {

    // Cap mirrors @Column(length=20) on ProviderEntityIdentification.cif.
    // The cap is per table and lives in the module that owns the column.
    public static final int CIF_MAX = 20;

    private ProviderColumnResolvers() {
    }

    public static String resolveCif(ProviderIdentification id) {
        return CifColumnTranslator.toColumn(id.vatNumber().value(), id.country().code());
    }
}
