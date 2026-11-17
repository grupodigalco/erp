package com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper;

import com.digalco.erp.purchase.note.domain.model.vo.VatBreakdownLine;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import com.digalco.erp.shared.infrastructure.erp.wingest.tax.VatBracketColumns;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

// The grouping of the breakdown lines of the document into the numbered tramos of the ERP. The
// correspondence between the VAT categories and the numbered tramos belongs to
// VatBracketColumns, the single owner shared with `sales` (ADR-063); this class only keeps the
// purchase-owned aggregation of the amounts of the document.
public final class PurchaseNoteVatTramos {

    public static final int TRAMO_COUNT = VatBracketColumns.TRAMO_COUNT;

    private PurchaseNoteVatTramos() {
    }

    public static int tramoOf(ProductVatType vatType) {
        return VatBracketColumns.tramoOf(vatType);
    }

    public static ProductVatType typeOf(int tramo) {
        return VatBracketColumns.typeOf(tramo);
    }

    // The taxable base of every tramo: the lines of the same category add up.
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

    // The tax amount of every tramo: the lines of the same category add up.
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
