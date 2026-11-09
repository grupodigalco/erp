package com.digalco.erp.provider.application.usecase;

import com.digalco.erp.provider.application.ports.ErpProviderReferenceGateway;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;

public final class LocateProviderUseCaseImpl implements LocateProviderUseCase {

    private final ErpProviderReferenceGateway gateway;

    public LocateProviderUseCaseImpl(ErpProviderReferenceGateway gateway) {
        this.gateway = gateway;
    }

    @Override
    public boolean existsByCode(Code code) {
        return gateway.existsByCode(code);
    }
}
