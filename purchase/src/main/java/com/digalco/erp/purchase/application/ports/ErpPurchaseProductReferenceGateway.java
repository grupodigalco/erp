package com.digalco.erp.purchase.application.ports;

import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;

public interface ErpPurchaseProductReferenceGateway {

    boolean existsProduct(ProductSku productSku);
}
