package com.digalco.erp.catalog.application.ports;

import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;

public interface ErpProductReferenceGateway {

    boolean existsBySku(ProductSku sku);
}
