package com.digalco.erp.catalog.application.usecase;

import com.digalco.erp.catalog.application.dto.ProductDto;
import com.digalco.erp.shared.result.Result;

public interface SyncProductUseCase {

    Result<ProductDto, ErrorSincronizacion> execute(ProductDto dto);
}
