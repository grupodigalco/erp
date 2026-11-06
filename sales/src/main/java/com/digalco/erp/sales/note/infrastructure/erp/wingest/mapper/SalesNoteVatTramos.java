package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper;

import com.digalco.erp.sales.note.domain.valueobjects.VatBreakdownLine;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

// The single owner of the correspondence between the VAT categories of the domain and the
// numbered tramos of the ERP (D3). The real DDL of albfacca is not verified (risk R1), so this
// class is the only place that has to change if Wingest numbers the tramos in another order.
public final class SalesNoteVatTramos {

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

    private SalesNoteVatTramos() {
    }

    public static int tramoOf(ProductVatType vatType) {
        Integer tramo = TRAMO_BY_TYPE.get(vatType);
        return tramo == null ? 0 : tramo;
    }

    public static ProductVatType typeOf(int tramo) {
        return TYPE_BY_TRAMO.get(tramo);
    }

    public static BigDecimal[] taxableBasesByTramo(List<VatBreakdownLine> breakdown) {
        BigDecimal[] bases = new BigDecimal[TRAMO_COUNT];
        Arrays.fill(bases, BigDecimal.ZERO);
        if (breakdown == null) {
            return bases;
        }
        for (VatBreakdownLine line : breakdown) {
            if (line == null || line.vatType() == null || line.taxableBase() == null) {
                continue;
            }
            int tramo = tramoOf(line.vatType());
            if (tramo == 0) {
                continue;
            }
            bases[tramo - 1] = bases[tramo - 1].add(line.taxableBase().value());
        }
        return bases;
    }

    public static BigDecimal[] taxAmountsByTramo(List<VatBreakdownLine> breakdown) {
        BigDecimal[] taxes = new BigDecimal[TRAMO_COUNT];
        Arrays.fill(taxes, BigDecimal.ZERO);
        if (breakdown == null) {
            return taxes;
        }
        for (VatBreakdownLine line : breakdown) {
            if (line == null || line.vatType() == null || line.taxAmount() == null) {
                continue;
            }
            int tramo = tramoOf(line.vatType());
            if (tramo == 0) {
                continue;
            }
            taxes[tramo - 1] = taxes[tramo - 1].add(line.taxAmount().value());
        }
        return taxes;
    }
}
