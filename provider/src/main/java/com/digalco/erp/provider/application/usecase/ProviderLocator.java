package com.digalco.erp.provider.application.usecase;

import com.digalco.erp.provider.application.ports.ErpProviderReferenceGateway;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;

public final class ProviderLocator implements LocateProviderUseCase {

    private final ErpProviderReferenceGateway gateway;

    public ProviderLocator(ErpProviderReferenceGateway gateway) {
        this.gateway = gateway;
    }

    @Override
    public boolean existsByCode(Code code) {
        return gateway.existsByCode(code);
    }
}
