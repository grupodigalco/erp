package com.digalco.erp.catalog.application.ports;

import com.digalco.erp.catalog.domain.entities.Product;
import com.digalco.erp.shared.application.ports.TechnicalError;
import com.digalco.erp.shared.result.Result;

public interface ErpCatalogGateway {

    Result<Product, TechnicalError> syncProduct(Product product);
}
