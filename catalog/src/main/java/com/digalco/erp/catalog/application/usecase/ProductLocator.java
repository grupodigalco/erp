package com.digalco.erp.catalog.application.usecase;

import com.digalco.erp.catalog.application.ports.ErpProductReferenceGateway;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;

public final class ProductLocator implements LocateProductUseCase {

    private final ErpProductReferenceGateway gateway;

    public ProductLocator(ErpProductReferenceGateway gateway) {
        this.gateway = gateway;
    }

    @Override
    public boolean existsBySku(ProductSku sku) {
        return gateway.existsBySku(sku);
    }
}
