package com.digalco.erp.shared.infrastructure.erp.wingest.tax;

import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;

import java.util.Map;

// The single owner of the correspondence between the VAT categories of the domain and the
// numbered tramos of the ERP (D3). It is shared by `sales` and `purchase` because both write
// twin tables with the same numbered tramos. The real DDL of albfacca is not verified (risk R1),
// so this class is the only place that has to change if Wingest numbers the tramos in another
// order.
public final class VatBracketColumns {

    public static final int TRAMO_COUNT = 5;

    private static final Map<ProductVatType, Integer> TRAMO_BY_TYPE = Map.of(
            ProductVatType.STANDARD, 1,
            ProductVatType.REDUCED, 2,
            ProductVatType.SUPER_REDUCED, 3,
            ProductVatType.SPECIAL, 4,
            ProductVatType.SUPER_REDUCED_SPECIAL, 5);

    private static final Map<Integer, ProductVatType> TYPE_BY_TRAMO = Map.of(
            1, ProductVatType.STANDARD,
            2, ProductVatType.REDUCED,
            3, ProductVatType.SUPER_REDUCED,
            4, ProductVatType.SPECIAL,
            5, ProductVatType.SUPER_REDUCED_SPECIAL);

    private VatBracketColumns() {
    }

    public static int tramoOf(ProductVatType vatType) {
        if (vatType == null) {
            return 0;
        }
        Integer tramo = TRAMO_BY_TYPE.get(vatType);
        return tramo == null ? 0 : tramo;
    }

    public static ProductVatType typeOf(int tramo) {
        return TYPE_BY_TRAMO.get(tramo);
    }
}
