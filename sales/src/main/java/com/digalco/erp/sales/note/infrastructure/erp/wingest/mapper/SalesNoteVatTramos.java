package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper;

import com.digalco.erp.sales.note.domain.valueobjects.VatBreakdownLine;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import com.digalco.erp.shared.infrastructure.erp.wingest.tax.VatBracketColumns;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

// The correspondence between the VAT categories of the domain and the numbered tramos of the
// ERP (D3) belongs to VatBracketColumns, the single owner shared with `purchase`. This class
// keeps the sales-owned grouping of the breakdown lines into the physical tramos.
public final class SalesNoteVatTramos {

    public static final int TRAMO_COUNT = VatBracketColumns.TRAMO_COUNT;

    private SalesNoteVatTramos() {
    }

    public static int tramoOf(ProductVatType vatType) {
        return VatBracketColumns.tramoOf(vatType);
    }

    public static ProductVatType typeOf(int tramo) {
        return VatBracketColumns.typeOf(tramo);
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
