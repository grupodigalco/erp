package com.digalco.erp.sales.note.domain.entities;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import com.digalco.erp.sales.note.domain.valueobjects.BatchNumber;
import com.digalco.erp.sales.note.domain.valueobjects.LineBatchAllocation;
import com.digalco.erp.sales.note.domain.valueobjects.LineCommercialPricing;
import com.digalco.erp.shared.domain.valueobjects.line.LineDescription;
import com.digalco.erp.sales.note.domain.valueobjects.LineDiscount;
import com.digalco.erp.sales.note.domain.valueobjects.LineHierarchy;
import com.digalco.erp.shared.domain.valueobjects.line.LineNumber;
import com.digalco.erp.sales.note.domain.valueobjects.LineTaxInfo;
import com.digalco.erp.shared.domain.valueobjects.quantity.Quantity;
import com.digalco.erp.sales.note.domain.valueobjects.SerialNumber;
import com.digalco.erp.sales.note.domain.valueobjects.VatRate;
import com.digalco.erp.sales.note.domain.valueobjects.WarrantyCoverage;
import com.digalco.erp.sales.note.domain.valueobjects.Weight;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("SalesNoteLine traceability")
class SalesNoteLineTraceabilityTest {

    private static final ProductSku SKU = ProductSku.create("SKU-001");

    private static final LineDescription DESCRIPTION = LineDescription.create("Router WiFi 6");

    private static final Weight WEIGHT = Weight.create(new BigDecimal("1.500"));

    private static final WarrantyCoverage WARRANTY = WarrantyCoverage.none();

    // The pricing is built with a unit quantity because a credit note carries a negative line
    // quantity and a negative line amount is not representable. The sign of the quantity belongs
    // to the document: the aggregate rejects a negative quantity unless the billing series is
    // RECTIFYING (ADR-054), so a line alone carries it without complaint.
    private static final LineCommercialPricing PRICING = LineCommercialPricing.create(
            Amount.create(new BigDecimal("20.00"), Currency.EUR),
            Amount.create(new BigDecimal("50.00"), Currency.EUR),
            LineDiscount.none(), Quantity.create(new BigDecimal("1")));

    private static final LineTaxInfo TAX_INFO = LineTaxInfo.create(ProductVatType.STANDARD,
            VatRate.create(new BigDecimal("21.00")));

    private static SalesNoteLine line(LineHierarchy hierarchy, Quantity quantity,
                                      List<SerialNumber> serialNumbers, List<LineBatchAllocation> batches) {
        return SalesNoteLine.create(hierarchy, SKU, DESCRIPTION, WEIGHT, null, quantity, WARRANTY, PRICING,
                TAX_INFO, serialNumbers, batches);
    }

    private static SalesNoteLine standaloneLine(Quantity quantity, List<SerialNumber> serialNumbers,
                                                List<LineBatchAllocation> batches) {
        return line(LineHierarchy.standalone(LineNumber.create(1)), quantity, serialNumbers, batches);
    }

    private static SerialNumber serial(String value) {
        return SerialNumber.create(value);
    }

    private static LineBatchAllocation allocation(String batchNumber, String quantity) {
        return LineBatchAllocation.create(BatchNumber.create(batchNumber),
                Quantity.create(new BigDecimal(quantity)));
    }

    @Test
    @DisplayName("a line without traceability is not tracked")
    void a_line_without_traceability_is_not_tracked() {
        SalesNoteLine line = standaloneLine(Quantity.create(new BigDecimal("2")), List.of(), List.of());

        assertThat(line.hasSerialNumbers()).isFalse();
        assertThat(line.hasBatches()).isFalse();
        assertThat(line.isTracked()).isFalse();
    }

    @Test
    @DisplayName("a line with one serial number per unit is tracked by serial numbers")
    void a_line_with_one_serial_number_per_unit_is_tracked_by_serial_numbers() {
        SalesNoteLine line = standaloneLine(Quantity.create(new BigDecimal("3")),
                List.of(serial("SN-1"), serial("SN-2"), serial("SN-3")), List.of());

        assertThat(line.hasSerialNumbers()).isTrue();
        assertThat(line.hasBatches()).isFalse();
        assertThat(line.isTracked()).isTrue();
        assertThat(line.serialNumbers()).hasSize(3);
    }

    @Test
    @DisplayName("a credit note line accepts as many serial numbers as the absolute quantity")
    void a_credit_note_line_accepts_as_many_serial_numbers_as_the_absolute_quantity() {
        SalesNoteLine line = standaloneLine(Quantity.create(new BigDecimal("-3")),
                List.of(serial("SN-1"), serial("SN-2"), serial("SN-3")), List.of());

        assertThat(line.serialNumbers()).hasSize(3);
    }

    @Test
    @DisplayName("a line whose serial number count differs from the quantity is rejected")
    void a_line_whose_serial_number_count_differs_from_the_quantity_is_rejected() {
        assertThatThrownBy(() -> standaloneLine(Quantity.create(new BigDecimal("3")),
                List.of(serial("SN-1"), serial("SN-2")), List.of()))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("serialNumbers");
    }

    @Test
    @DisplayName("a line with duplicate serial numbers is rejected")
    void a_line_with_duplicate_serial_numbers_is_rejected() {
        assertThatThrownBy(() -> standaloneLine(Quantity.create(new BigDecimal("2")),
                List.of(serial("SN-1"), serial("SN-1")), List.of()))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must not contain duplicates");
    }

    @Test
    @DisplayName("a line whose batch allocations sum to the quantity is tracked by batches")
    void a_line_whose_batch_allocations_sum_to_the_quantity_is_tracked_by_batches() {
        SalesNoteLine line = standaloneLine(Quantity.create(new BigDecimal("100")), List.of(),
                List.of(allocation("B-1", "10"), allocation("B-2", "85"), allocation("B-3", "5")));

        assertThat(line.hasBatches()).isTrue();
        assertThat(line.hasSerialNumbers()).isFalse();
        assertThat(line.isTracked()).isTrue();
        assertThat(line.batches()).hasSize(3);
    }

    @Test
    @DisplayName("a credit note line accepts batch allocations with negative quantities")
    void a_credit_note_line_accepts_batch_allocations_with_negative_quantities() {
        SalesNoteLine line = standaloneLine(Quantity.create(new BigDecimal("-100")), List.of(),
                List.of(allocation("B-1", "-10"), allocation("B-2", "-85"), allocation("B-3", "-5")));

        assertThat(line.batches()).hasSize(3);
    }

    @Test
    @DisplayName("a line whose batch allocations do not sum to the quantity is rejected")
    void a_line_whose_batch_allocations_do_not_sum_to_the_quantity_is_rejected() {
        assertThatThrownBy(() -> standaloneLine(Quantity.create(new BigDecimal("100")), List.of(),
                List.of(allocation("B-1", "10"), allocation("B-2", "85"))))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must sum exactly to the line quantity");
    }

    @Test
    @DisplayName("a line with duplicate batch numbers is rejected")
    void a_line_with_duplicate_batch_numbers_is_rejected() {
        assertThatThrownBy(() -> standaloneLine(Quantity.create(new BigDecimal("20")), List.of(),
                List.of(allocation("B-1", "10"), allocation("B-1", "10"))))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must not contain duplicate batch allocations");
    }

    @Test
    @DisplayName("a line with serial numbers and batch allocations at the same time is rejected")
    void a_line_with_serial_numbers_and_batch_allocations_at_the_same_time_is_rejected() {
        assertThatThrownBy(() -> standaloneLine(Quantity.create(new BigDecimal("1")),
                List.of(serial("SN-1")), List.of(allocation("B-1", "1"))))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("at the same time");
    }

    @Test
    @DisplayName("a pack header line with serial numbers is rejected")
    void a_pack_header_line_with_serial_numbers_is_rejected() {
        assertThatThrownBy(() -> line(LineHierarchy.packHeader(LineNumber.create(1)),
                Quantity.create(new BigDecimal("1")), List.of(serial("SN-1")), List.of()))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("PACK_HEADER");
    }

    @Test
    @DisplayName("a pack header line with batch allocations is rejected")
    void a_pack_header_line_with_batch_allocations_is_rejected() {
        assertThatThrownBy(() -> line(LineHierarchy.packHeader(LineNumber.create(1)),
                Quantity.create(new BigDecimal("1")), List.of(), List.of(allocation("B-1", "1"))))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("PACK_HEADER");
    }

    @Test
    @DisplayName("a workshop extension line with serial numbers is rejected")
    void a_workshop_extension_line_with_serial_numbers_is_rejected() {
        assertThatThrownBy(() -> line(
                LineHierarchy.workshopExtension(LineNumber.create(2), LineNumber.create(1)),
                Quantity.create(new BigDecimal("1")), List.of(serial("SN-1")), List.of()))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("WORKSHOP_EXTENSION");
    }

    @Test
    @DisplayName("a workshop extension line with batch allocations is rejected")
    void a_workshop_extension_line_with_batch_allocations_is_rejected() {
        assertThatThrownBy(() -> line(
                LineHierarchy.workshopExtension(LineNumber.create(2), LineNumber.create(1)),
                Quantity.create(new BigDecimal("1")), List.of(), List.of(allocation("B-1", "1"))))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("WORKSHOP_EXTENSION");
    }

    @Test
    @DisplayName("a warranty extension line with serial numbers is rejected")
    void a_warranty_extension_line_with_serial_numbers_is_rejected() {
        assertThatThrownBy(() -> line(
                LineHierarchy.warrantyExtension(LineNumber.create(2), LineNumber.create(1)),
                Quantity.create(new BigDecimal("1")), List.of(serial("SN-1")), List.of()))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("WARRANTY_EXTENSION");
    }

    @Test
    @DisplayName("a warranty extension line with batch allocations is rejected")
    void a_warranty_extension_line_with_batch_allocations_is_rejected() {
        assertThatThrownBy(() -> line(
                LineHierarchy.warrantyExtension(LineNumber.create(2), LineNumber.create(1)),
                Quantity.create(new BigDecimal("1")), List.of(), List.of(allocation("B-1", "1"))))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("WARRANTY_EXTENSION");
    }
}
