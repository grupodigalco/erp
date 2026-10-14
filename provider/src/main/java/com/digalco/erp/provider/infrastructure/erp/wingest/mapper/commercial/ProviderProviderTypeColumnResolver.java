package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.commercial;

import com.digalco.erp.provider.domain.valueobjects.ProviderType;

public final class ProviderProviderTypeColumnResolver {

    private ProviderProviderTypeColumnResolver() {
    }

    public static boolean toColumn(ProviderType providerType) {
        return providerType == ProviderType.CREDITOR;
    }

    public static ProviderType toDomain(boolean acreedor) {
        return acreedor ? ProviderType.CREDITOR : ProviderType.PROVIDER;
    }
}
