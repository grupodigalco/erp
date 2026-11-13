package com.digalco.erp.provider.infrastructure.erp.wingest.mapper;

public final class ProviderColumnResolvers {

    // Cap mirrors @Column(length=20) on ProviderEntityIdentification.cif.
    // The cap is per table and lives in the module that owns the column.
    public static final int CIF_MAX = 20;

    private ProviderColumnResolvers() {
    }
}
