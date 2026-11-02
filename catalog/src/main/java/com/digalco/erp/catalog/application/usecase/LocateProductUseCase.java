package com.digalco.erp.catalog.application.usecase;

import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;

public interface LocateProductUseCase {

    boolean existsBySku(ProductSku sku);
}
