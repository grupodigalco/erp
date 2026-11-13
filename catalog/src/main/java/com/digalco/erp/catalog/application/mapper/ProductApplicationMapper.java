package com.digalco.erp.catalog.application.mapper;

import com.digalco.erp.catalog.application.dto.ProductDto;
import com.digalco.erp.catalog.domain.entities.Product;
import com.digalco.erp.catalog.domain.valueobjects.Category;
import com.digalco.erp.catalog.domain.valueobjects.ProductName;
import com.digalco.erp.catalog.domain.valueobjects.ProductType;
import com.digalco.erp.shared.domain.valueobjects.fiscal.IntrastatCode;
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
                intrastatCode(dto.intrastatCode()),
                ProductVatType.parse(dto.vatType()));
    }

    // The "no customs" default is a mapper policy and not a value object invariant (ADR-007
    // §3.2), but the DTO -> Domain path is the validated one (ADR-007 §3.3): the default is
    // built through the validated factory, which accepts it because "1" is a valid heading.
    // Any other value goes through the same factory, which rejects a malformed heading
    // with a 422.
    private static IntrastatCode intrastatCode(String raw) {
        if (raw == null || raw.isBlank()) {
            return IntrastatCode.create(IntrastatCode.NO_CUSTOMS);
        }
        return IntrastatCode.create(raw);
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
                product.type().name(),
                product.serialTracked(),
                product.intrastatCode().value(),
                product.vatType().name());
    }
}
