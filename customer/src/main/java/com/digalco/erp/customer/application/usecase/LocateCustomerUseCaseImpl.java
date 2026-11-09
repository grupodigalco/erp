package com.digalco.erp.customer.application.usecase;

import com.digalco.erp.customer.application.ports.ErpCustomerReferenceGateway;
import com.digalco.erp.customer.application.projection.CustomerReferenceProjection;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;

import java.util.Optional;

public final class LocateCustomerUseCaseImpl implements LocateCustomerUseCase {

    private final ErpCustomerReferenceGateway gateway;

    public LocateCustomerUseCaseImpl(ErpCustomerReferenceGateway gateway) {
        this.gateway = gateway;
    }

    @Override
    public Optional<CustomerReferenceProjection> locate(Code code) {
        return gateway.findReferenceByCode(code);
    }
}
