package com.digalco.erp.provider.application.usecase;

import com.digalco.erp.provider.application.ports.ErpProviderGateway;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;

public final class LocateProviderUseCaseImpl implements LocateProviderUseCase {

    private final ErpProviderGateway gateway;

    public LocateProviderUseCaseImpl(ErpProviderGateway gateway) {
        this.gateway = gateway;
    }

    @Override
    public boolean existsByCode(Code code) {
        return gateway.existsByCode(code);
    }
}
