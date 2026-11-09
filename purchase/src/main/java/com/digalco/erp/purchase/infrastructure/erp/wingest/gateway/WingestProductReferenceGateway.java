package com.digalco.erp.purchase.infrastructure.erp.wingest.gateway;

import com.digalco.erp.catalog.application.usecase.LocateProductUseCase;
import com.digalco.erp.purchase.application.ports.ErpProductReferenceGateway;
import com.digalco.erp.shared.domain.exception.InvalidProductSkuException;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

// The bean name is qualified with the module because the catalog module already publishes an
// adapter with the same class name for its own product reference port.
@Component("purchaseWingestProductReferenceGateway")
@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")
public class WingestProductReferenceGateway implements ErpProductReferenceGateway {

    private static final Logger log = LoggerFactory.getLogger(WingestProductReferenceGateway.class);

    private final LocateProductUseCase locateProductUseCase;

    public WingestProductReferenceGateway(LocateProductUseCase locateProductUseCase) {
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
            log.debug("existsProduct productCode={} rejected by the product sku invariant", productCode);
            return false;
        }
        return locateProductUseCase.existsBySku(sku);
    }
}
