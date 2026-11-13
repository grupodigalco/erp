package com.digalco.erp.purchase.infrastructure.gateway;

import com.digalco.erp.catalog.application.usecase.LocateProductUseCase;
import com.digalco.erp.purchase.application.ports.ErpPurchaseProductReferenceGateway;
import com.digalco.erp.shared.domain.exception.InvalidProductSkuException;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

// The product reference is resolved through the public application API of the module that owns the
// article table, so this adapter never talks to the external ERP and it is not bound to the vendor
// selector: it exists whatever the active adapter is (ADR-048).
@Component
public class ProductReferenceGateway implements ErpPurchaseProductReferenceGateway {

    private static final Logger log = LoggerFactory.getLogger(ProductReferenceGateway.class);

    private final LocateProductUseCase locateProductUseCase;

    public ProductReferenceGateway(LocateProductUseCase locateProductUseCase) {
        this.locateProductUseCase = locateProductUseCase;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsProduct(String productCode) {
        log.debug("existsProduct productCode={}", productCode);
        ProductSku sku;
        try {
            sku = ProductSku.create(productCode);
        } catch (InvalidProductSkuException e) {
            // The article code of the external ERP is a twenty character column, so a code the
            // product sku invariant rejects cannot exist there. The answer is "it does not
            // exist", not an error of the request.
            log.debug("existsProduct productCode={} rejectedBy=productSkuInvariant", productCode);
            return false;
        }
        return locateProductUseCase.existsBySku(sku);
    }
}
