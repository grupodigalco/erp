package com.digalco.erp.shared.infrastructure.erp.wingest.tax;

import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public final class ProductVatTypeColumnTranslator {

    // This class is the only place that knows how Wingest writes the VAT category in
    // articulo.TIPIVAART / albfacli.TIPIVAART. The public REST contract speaks the semantic
    // tokens of ProductVatType, never these physical codes.
    private static final Map<ProductVatType, String> COLUMN_BY_TYPE = Map.of(
            ProductVatType.STANDARD, "N",
            ProductVatType.REDUCED, "R",
            ProductVatType.SUPER_REDUCED, "S",
            ProductVatType.SPECIAL, "L",
            ProductVatType.SUPER_REDUCED_SPECIAL, "T");

    private static final Map<String, ProductVatType> TYPE_BY_COLUMN = Map.of(
            "N", ProductVatType.STANDARD,
            "R", ProductVatType.REDUCED,
            "S", ProductVatType.SUPER_REDUCED,
            "L", ProductVatType.SPECIAL,
            "T", ProductVatType.SUPER_REDUCED_SPECIAL);

    private ProductVatTypeColumnTranslator() {
    }

    public static String toColumn(ProductVatType vatType) {
        return COLUMN_BY_TYPE.get(vatType);
    }

    // Lenient read path: the column is char(1) and may carry padding, and legacy rows may hold
    // a blank value, so an unusable code means "absent", never an exception.
    public static Optional<ProductVatType> toDomain(String columnValue) {
        if (columnValue == null || columnValue.isBlank()) {
            return Optional.empty();
        }
        String normalized = columnValue.trim().toUpperCase(Locale.ROOT);
        return Optional.ofNullable(TYPE_BY_COLUMN.get(normalized));
    }
}
