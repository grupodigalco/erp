package com.digalco.erp.purchase.note.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteException;
import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteValueException;
import com.digalco.erp.purchase.note.domain.model.vo.BatchNumber;
import com.digalco.erp.purchase.note.domain.model.vo.LineBatchAllocation;
import com.digalco.erp.purchase.note.domain.model.vo.LineCommercialPricing;
import com.digalco.erp.purchase.note.domain.model.vo.LineDiscount;
import com.digalco.erp.purchase.note.domain.model.vo.LineTaxInfo;
import com.digalco.erp.purchase.note.domain.model.vo.SerialNumber;
import com.digalco.erp.purchase.note.domain.model.vo.Weight;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;
import com.digalco.erp.shared.domain.valueobjects.line.LineDescription;
import com.digalco.erp.shared.domain.valueobjects.line.LineNumber;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.quantity.Quantity;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import com.digalco.erp.shared.domain.valueobjects.temporal.WarrantyDays;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("PurchaseNoteLine entity")
class PurchaseNoteLineTest {

    private static Amount eur(String value) {
        return Amount.create(new BigDecimal(value), Currency.EUR);
    }

    private static PurchaseNoteLine aLine(Quantity quantity, List<SerialNumber> serialNumbers,
                                           List<LineBatchAllocation> batches) {
        return PurchaseNoteLine.create(LineNumber.create(1), ProductSku.create("ART-1"),
                LineDescription.create("Producto"), Weight.create(new BigDecimal("1.500")), quantity,
                WarrantyDays.create(-1),
                LineCommercialPricing.create(eur("10.00"), eur("15.00"), LineDiscount.none(), quantity),
                LineTaxInfo.create(ProductVatType.STANDARD,
                        com.digalco.erp.purchase.note.domain.model.vo.VatRate.create(new BigDecimal("21.00"))),
                serialNumbers, batches);
    }

    @Test
    @DisplayName("a line carries its number, its sku and its traceability")
    void aLineCarriesItsNumberItsSkuAndItsTraceability() {
        PurchaseNoteLine line = aLine(Quantity.create(new BigDecimal("2.000")), List.of(), List.of());

        assertThat(line.lineNumber().value()).isEqualTo(1);
        assertThat(line.sku().value()).isEqualTo("ART-1");
        assertThat(line.lineTotal().value()).isEqualByComparingTo("30.00");
        assertThat(line.vatType()).isEqualTo(ProductVatType.STANDARD);
    }

    @Test
    @DisplayName("an absent line number is rejected")
    void anAbsentLineNumberIsRejected() {
        assertThatThrownBy(() -> PurchaseNoteLine.create(null, ProductSku.create("ART-1"),
                LineDescription.create("Producto"), Weight.create(new BigDecimal("1.500")),
                Quantity.create(new BigDecimal("2.000")), WarrantyDays.create(-1),
                LineCommercialPricing.create(eur("10.00"), eur("15.00"), LineDiscount.none(),
                        Quantity.create(new BigDecimal("2.000"))),
                LineTaxInfo.create(ProductVatType.STANDARD,
                        com.digalco.erp.purchase.note.domain.model.vo.VatRate.create(new BigDecimal("21.00"))),
                List.of(), List.of()))
                .isInstanceOf(InvalidPurchaseNoteException.class)
                .hasMessageContaining("line.lineNumber");
    }

    @Test
    @DisplayName("a line cannot carry serial numbers and batch allocations at the same time")
    void aLineCannotCarrySerialNumbersAndBatchAllocationsAtTheSameTime() {
        assertThatThrownBy(() -> aLine(Quantity.create(new BigDecimal("2.000")),
                List.of(SerialNumber.create("SN-1"), SerialNumber.create("SN-2")),
                List.of(LineBatchAllocation.create(BatchNumber.create("LOTE-1"),
                        Quantity.create(new BigDecimal("2.000"))))))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("a line cannot carry serial numbers and batch allocations");
    }

    @Test
    @DisplayName("the serial numbers of a line must be distinct")
    void theSerialNumbersOfALineMustBeDistinct() {
        assertThatThrownBy(() -> aLine(Quantity.create(new BigDecimal("2.000")),
                List.of(SerialNumber.create("SN-1"), SerialNumber.create("SN-1")), List.of()))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("must not contain duplicates");
    }

    @Test
    @DisplayName("a line carries exactly one serial number per unit of its quantity")
    void aLineCarriesExactlyOneSerialNumberPerUnitOfItsQuantity() {
        assertThatThrownBy(() -> aLine(Quantity.create(new BigDecimal("2.000")),
                List.of(SerialNumber.create("SN-1")), List.of()))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("must contain exactly one serial number per unit");
    }

    @Test
    @DisplayName("a fractional quantity cannot carry serial numbers")
    void aFractionalQuantityCannotCarrySerialNumbers() {
        assertThatThrownBy(() -> aLine(Quantity.create(new BigDecimal("1.500")),
                List.of(SerialNumber.create("SN-1"), SerialNumber.create("SN-2")), List.of()))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("must be a whole number to assign serial numbers");
    }

    @Test
    @DisplayName("the batch allocations of a line must be distinct")
    void theBatchAllocationsOfALineMustBeDistinct() {
        assertThatThrownBy(() -> aLine(Quantity.create(new BigDecimal("2.000")), List.of(),
                List.of(LineBatchAllocation.create(BatchNumber.create("LOTE-1"),
                                Quantity.create(new BigDecimal("1.000"))),
                        LineBatchAllocation.create(BatchNumber.create("LOTE-1"),
                                Quantity.create(new BigDecimal("1.000"))))))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("must not contain duplicate batch allocations");
    }

    @Test
    @DisplayName("the batch allocations of a line must sum exactly to its quantity")
    void theBatchAllocationsOfALineMustSumExactlyToItsQuantity() {
        assertThatThrownBy(() -> aLine(Quantity.create(new BigDecimal("2.000")), List.of(),
                List.of(LineBatchAllocation.create(BatchNumber.create("LOTE-1"),
                        Quantity.create(new BigDecimal("1.000"))))))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("must sum exactly to the line quantity");
    }

    @Test
    @DisplayName("the delegated accessors of a line tolerate the absent sub value objects")
    void theDelegatedAccessorsOfALineTolerateTheAbsentSubValueObjects() {
        PurchaseNoteLine line = new PurchaseNoteLine(null, null, null, null, null, null, null, null, null, null);

        assertThat(line.lineNumber()).isNull();
        assertThat(line.lineTotal()).isNull();
        assertThat(line.vatType()).isNull();
        assertThat(line.serialNumbers()).isEmpty();
        assertThat(line.batches()).isEmpty();
    }
}
