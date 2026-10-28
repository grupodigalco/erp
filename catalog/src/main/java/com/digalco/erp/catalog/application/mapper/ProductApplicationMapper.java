package com.digalco.erp.catalog.application.mapper;

import com.digalco.erp.catalog.application.dto.ProductDto;
import com.digalco.erp.catalog.domain.entities.Product;
import com.digalco.erp.catalog.domain.valueobjects.Category;
import com.digalco.erp.catalog.domain.valueobjects.IntrastatCode;
import com.digalco.erp.catalog.domain.valueobjects.ProductName;
import com.digalco.erp.catalog.domain.valueobjects.ProductType;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import com.digalco.erp.shared.domain.valueobjects.temporal.WarrantyDays;

public final class ProductApplicationMapper {

    private ProductApplicationMapper() {
    }

    public static Product toDomain(ProductDto dto) {
        return Product.create(
                ProductSku.create(dto.sku()),
                ProductName.create(dto.name()),
                dto.description(),
                WarrantyDays.create(dto.warrantyDays() == null
                        ? WarrantyDays.NO_WARRANTY
                        : dto.warrantyDays()),
                dto.obsolete(),
                dto.notes(),
                Category.create(dto.category()),
                ProductType.parse(dto.type()),
                dto.serialTracked(),
                IntrastatCode.create(dto.intrastatCode()),
                ProductVatType.fromCode(dto.vatType()));
    }

    public static ProductDto toDto(Product product) {
        return new ProductDto(
                product.sku().value(),
                product.name().value(),
                product.description(),
                product.warrantyDays().value(),
                product.obsolete(),
                product.notes(),
                product.category().value(),
                product.type().code(),
                product.serialTracked(),
                product.intrastatCode().value(),
                product.vatType().code());
    }
}
