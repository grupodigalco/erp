package com.digalco.erp.catalog.application.usecase;

import com.digalco.erp.catalog.application.dto.ProductDto;
import com.digalco.erp.catalog.application.mapper.ProductApplicationMapper;
import com.digalco.erp.catalog.application.ports.ErpCatalogGateway;
import com.digalco.erp.catalog.application.ports.TechnicalError;
import com.digalco.erp.catalog.domain.entities.Product;
import com.digalco.erp.shared.domain.exception.DomainException;
import com.digalco.erp.shared.result.Result;

public class SyncProductUseCaseImpl implements SyncProductUseCase {

    private final ErpCatalogGateway gateway;

    public SyncProductUseCaseImpl(ErpCatalogGateway gateway) {
        this.gateway = gateway;
    }

    @Override
    public Result<ProductDto, ErrorSincronizacion> execute(ProductDto dto) {
        if (dto == null) {
            return new Result.Error<>(new ErrorSincronizacion.ValidationError(
                    "Product DTO must not be null"));
        }

        final Product product;
        try {
            product = ProductApplicationMapper.toDomain(dto);
        } catch (DomainException ex) {
            return new Result.Error<>(new ErrorSincronizacion.ValidationError(ex.getMessage()));
        }

        return switch (gateway.syncProduct(product)) {
            case Result.Ok<Product, TechnicalError> ok ->
                    new Result.Ok<>(ProductApplicationMapper.toDto(ok.value()));
            case Result.Error<Product, TechnicalError> err ->
                    new Result.Error<>(new ErrorSincronizacion.TechnicalError(err.cause().message()));
        };
    }
}
