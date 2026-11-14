package com.digalco.erp.sales.note.domain.entities;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import com.digalco.erp.shared.domain.valueobjects.billing.BillingSeries;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentCurrency;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentDates;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentObservations;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentTotals;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentVatRates;
import com.digalco.erp.sales.note.domain.valueobjects.LineCommercialPricing;
import com.digalco.erp.shared.domain.valueobjects.line.LineDescription;
import com.digalco.erp.sales.note.domain.valueobjects.LineDiscount;
import com.digalco.erp.sales.note.domain.valueobjects.LineHierarchy;
import com.digalco.erp.shared.domain.valueobjects.line.LineNumber;
import com.digalco.erp.sales.note.domain.valueobjects.LineRole;
import com.digalco.erp.sales.note.domain.valueobjects.LineTaxInfo;
import com.digalco.erp.shared.domain.valueobjects.fiscal.NoteNumber;
import com.digalco.erp.sales.note.domain.valueobjects.NoteReference;
import com.digalco.erp.sales.note.domain.valueobjects.ObservationText;
import com.digalco.erp.shared.domain.valueobjects.quantity.Quantity;
import com.digalco.erp.sales.note.domain.valueobjects.References;
import com.digalco.erp.sales.note.domain.valueobjects.SalesCustomer;
import com.digalco.erp.sales.note.domain.valueobjects.SalesNoteId;
import com.digalco.erp.sales.note.domain.valueobjects.ShippingDetails;
import com.digalco.erp.sales.note.domain.valueobjects.TaxConfiguration;
import com.digalco.erp.sales.note.domain.valueobjects.VatBreakdownLine;
import com.digalco.erp.sales.note.domain.valueobjects.VatExemption;
import com.digalco.erp.sales.note.domain.valueobjects.VatRate;
import com.digalco.erp.sales.note.domain.valueobjects.WarrantyCoverage;
import com.digalco.erp.sales.note.domain.valueobjects.Weight;
import com.digalco.erp.shared.domain.valueobjects.address.Address;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;
import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("SalesNote lines integrity")
class SalesNoteLinesIntegrityTest {

    private static SalesNoteLine line(LineHierarchy hierarchy, String total, Currency currency) {
        return SalesNoteLine.create(hierarchy,
                com.digalco.erp.shared.domain.valueobjects.identity.ProductSku.create("SKU-001"),
                LineDescription.create("Router WiFi 6"),
                Weight.ZERO,
                null,
                Quantity.create(new BigDecimal("1")),
                WarrantyCoverage.none(),
                LineCommercialPricing.create(
                        Amount.create(new BigDecimal("0.00"), currency),
                        Amount.create(new BigDecimal(total), currency),
                        LineDiscount.none(),
                        Quantity.create(new BigDecimal("1"))),
                LineTaxInfo.create(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00"))),
                List.of(), List.of());
    }

    private static SalesNoteLine standalone(int lineNumber, String total, Currency currency) {
        return line(LineHierarchy.standalone(LineNumber.create(lineNumber)), total, currency);
    }

    private static SalesNoteLine packHeader(int lineNumber, Currency currency) {
        return packHeader(lineNumber, "0.00", currency);
    }

    private static SalesNoteLine packHeader(int lineNumber, String total, Currency currency) {
        return line(LineHierarchy.packHeader(LineNumber.create(lineNumber)), total, currency);
    }

    private static SalesNoteLine packComponent(int lineNumber, int parent, boolean main, String total,
                                               Currency currency) {
        return line(LineHierarchy.packComponent(LineNumber.create(lineNumber), LineNumber.create(parent), main),
                total, currency);
    }

    private static SalesNoteLine extension(int lineNumber, int parent, LineRole role, Currency currency) {
        LineHierarchy hierarchy = role == LineRole.WORKSHOP_EXTENSION
                ? LineHierarchy.workshopExtension(LineNumber.create(lineNumber), LineNumber.create(parent))
                : LineHierarchy.warrantyExtension(LineNumber.create(lineNumber), LineNumber.create(parent));
        return line(hierarchy, "0.00", currency);
    }

    private static DocumentTotals totals(String base, Currency currency) {
        BigDecimal baseValue = new BigDecimal(base);
        BigDecimal taxValue = baseValue.multiply(new BigDecimal("0.21")).setScale(2,
                java.math.RoundingMode.HALF_UP);
        VatBreakdownLine breakdown = VatBreakdownLine.create(ProductVatType.STANDARD,
                VatRate.create(new BigDecimal("21.00")),
                Amount.create(baseValue, currency),
                Amount.create(taxValue, currency),
                Amount.create(baseValue.add(taxValue), currency));
        return DocumentTotals.create(Amount.create(baseValue, currency),
                Amount.create(taxValue, currency),
                Amount.create(new BigDecimal("0.00"), currency),
                Amount.create(baseValue.add(taxValue), currency),
                List.of(breakdown));
    }

    private static ShippingDetails shippingWithFreight(Amount freightCost) {
        Address address = Address.create("CALLE", "Main Street", "1", "2", "A", "Madrid", "28001", "Madrid",
                "ES", "Spain");
        return ShippingDetails.create(TransportType.PAID, address, null, null, null, null, freightCost);
    }

    private static SalesNote create(List<SalesNoteLine> lines, DocumentTotals totals, Currency currency) {
        return create(lines, totals, currency, null);
    }

    private static SalesNote create(List<SalesNoteLine> lines, DocumentTotals totals, Currency currency,
                                    ShippingDetails shippingDetails) {
        TaxConfiguration taxConfiguration = TaxConfiguration.create(VatRegime.of("ES"), VatExemption.NONE,
                DocumentVatRates.create(new LinkedHashMap<>()), null);
        return SalesNote.create(SalesNoteId.create(Exercise.create(2024), NoteNumber.create(15)), BillingSeries.MAIN,
                DocumentDates.create(null, null,
                        com.digalco.erp.shared.domain.valueobjects.temporal.Date.of(LocalDate.of(2024, 1, 15))),
                References.create(NoteReference.create("ORD-1"), NoteReference.create("CUST-1"),
                        NoteReference.create("WEB-1")),
                SalesCustomer.create(Code.create(7), TradeName.create("Acme")), null, null, BillingType.MONTHLY,
                taxConfiguration, totals, shippingDetails,
                DocumentObservations.create(ObservationText.create("public"), ObservationText.create("internal")),
                DocumentCurrency.create(currency, null), lines);
    }

    @Test
    @DisplayName("a note with a standalone line matching the taxable base is accepted")
    void a_note_with_a_standalone_line_matching_the_taxable_base_is_accepted() {
        SalesNote note = create(List.of(standalone(1, "100.00", Currency.EUR)),
                totals("100.00", Currency.EUR), Currency.EUR);

        assertThat(note.lines()).hasSize(1);
        assertThat(note.lines().get(0).lineNumber()).isEqualTo(LineNumber.create(1));
    }

    @Test
    @DisplayName("a note with a pack header and one main component is accepted")
    void a_note_with_a_pack_header_and_one_main_component_is_accepted() {
        SalesNote note = create(List.of(packHeader(1, Currency.EUR),
                        packComponent(2, 1, true, "100.00", Currency.EUR)),
                totals("100.00", Currency.EUR), Currency.EUR);

        assertThat(note.lines()).hasSize(2);
    }

    @Test
    @DisplayName("two lines with the same line number are rejected")
    void two_lines_with_the_same_line_number_are_rejected() {
        assertThatThrownBy(() -> create(List.of(standalone(1, "50.00", Currency.EUR),
                        standalone(1, "50.00", Currency.EUR)), totals("100.00", Currency.EUR), Currency.EUR))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("lines");
    }

    @Test
    @DisplayName("a line whose parent does not exist is rejected")
    void a_line_whose_parent_does_not_exist_is_rejected() {
        assertThatThrownBy(() -> create(List.of(standalone(1, "100.00", Currency.EUR),
                        packComponent(2, 5, true, "0.00", Currency.EUR)),
                totals("100.00", Currency.EUR), Currency.EUR))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("lines");
    }

    @Test
    @DisplayName("a line whose parent has a greater line number is rejected")
    void a_line_whose_parent_has_a_greater_line_number_is_rejected() {
        assertThatThrownBy(() -> create(List.of(standalone(5, "100.00", Currency.EUR),
                        packComponent(2, 5, true, "0.00", Currency.EUR)),
                totals("100.00", Currency.EUR), Currency.EUR))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("lines");
    }

    @Test
    @DisplayName("a pack component hanging from a standalone line is rejected")
    void a_pack_component_hanging_from_a_standalone_line_is_rejected() {
        assertThatThrownBy(() -> create(List.of(standalone(1, "100.00", Currency.EUR),
                        packComponent(2, 1, true, "0.00", Currency.EUR)),
                totals("100.00", Currency.EUR), Currency.EUR))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("lines");
    }

    @Test
    @DisplayName("a workshop extension hanging from a pack header is rejected")
    void a_workshop_extension_hanging_from_a_pack_header_is_rejected() {
        assertThatThrownBy(() -> create(List.of(packHeader(1, Currency.EUR),
                        packComponent(2, 1, true, "100.00", Currency.EUR),
                        extension(3, 1, LineRole.WORKSHOP_EXTENSION, Currency.EUR)),
                totals("100.00", Currency.EUR), Currency.EUR))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("lines");
    }

    @Test
    @DisplayName("a workshop extension hanging from a standalone line is accepted")
    void a_workshop_extension_hanging_from_a_standalone_line_is_accepted() {
        SalesNote note = create(List.of(standalone(1, "100.00", Currency.EUR),
                        extension(2, 1, LineRole.WORKSHOP_EXTENSION, Currency.EUR)),
                totals("100.00", Currency.EUR), Currency.EUR);

        assertThat(note.lines()).hasSize(2);
    }

    @Test
    @DisplayName("a warranty extension hanging from a pack component is accepted")
    void a_warranty_extension_hanging_from_a_pack_component_is_accepted() {
        SalesNote note = create(List.of(packHeader(1, Currency.EUR),
                        packComponent(2, 1, true, "100.00", Currency.EUR),
                        extension(3, 2, LineRole.WARRANTY_EXTENSION, Currency.EUR)),
                totals("100.00", Currency.EUR), Currency.EUR);

        assertThat(note.lines()).hasSize(3);
    }

    @Test
    @DisplayName("a pack header with a parent line number is rejected")
    void a_pack_header_with_a_parent_line_number_is_rejected() {
        SalesNoteLine nested = new SalesNoteLine(
                new LineHierarchy(LineNumber.create(3), LineRole.PACK_HEADER,
                        Optional.of(LineNumber.create(1)), false),
                com.digalco.erp.shared.domain.valueobjects.identity.ProductSku.create("SKU-001"),
                LineDescription.create("Router WiFi 6"), Weight.ZERO, null,
                Quantity.create(new BigDecimal("1")), WarrantyCoverage.none(),
                LineCommercialPricing.create(Amount.create(new BigDecimal("0.00"), Currency.EUR),
                        Amount.create(new BigDecimal("0.00"), Currency.EUR), LineDiscount.none(),
                        Quantity.create(new BigDecimal("1"))),
                LineTaxInfo.create(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00"))),
                List.of(), List.of());

        assertThatThrownBy(() -> create(List.of(standalone(1, "100.00", Currency.EUR), nested),
                totals("100.00", Currency.EUR), Currency.EUR))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("lines");
    }

    @Test
    @DisplayName("a pack header without components is rejected")
    void a_pack_header_without_components_is_rejected() {
        assertThatThrownBy(() -> create(List.of(packHeader(1, Currency.EUR)),
                totals("100.00", Currency.EUR), Currency.EUR))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("lines");
    }

    @Test
    @DisplayName("a pack with two main components is rejected")
    void a_pack_with_two_main_components_is_rejected() {
        assertThatThrownBy(() -> create(List.of(packHeader(1, Currency.EUR),
                        packComponent(2, 1, true, "50.00", Currency.EUR),
                        packComponent(3, 1, true, "50.00", Currency.EUR)),
                totals("100.00", Currency.EUR), Currency.EUR))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("lines");
    }

    @Test
    @DisplayName("a pack without a main component is rejected")
    void a_pack_without_a_main_component_is_rejected() {
        assertThatThrownBy(() -> create(List.of(packHeader(1, Currency.EUR),
                        packComponent(2, 1, false, "50.00", Currency.EUR),
                        packComponent(3, 1, false, "50.00", Currency.EUR)),
                totals("100.00", Currency.EUR), Currency.EUR))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("lines");
    }

    @Test
    @DisplayName("a pack whose main component is not the first one is rejected")
    void a_pack_whose_main_component_is_not_the_first_one_is_rejected() {
        assertThatThrownBy(() -> create(List.of(packHeader(1, Currency.EUR),
                        packComponent(2, 1, false, "50.00", Currency.EUR),
                        packComponent(3, 1, true, "50.00", Currency.EUR)),
                totals("100.00", Currency.EUR), Currency.EUR))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("lines");
    }

    @Test
    @DisplayName("a line in a currency other than the document currency is rejected")
    void a_line_in_a_currency_other_than_the_document_currency_is_rejected() {
        assertThatThrownBy(() -> create(List.of(standalone(1, "100.00", Currency.USD)),
                totals("100.00", Currency.EUR), Currency.EUR))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("lines");
    }

    @Test
    @DisplayName("a pack header with a non zero line total is rejected")
    void a_pack_header_with_a_non_zero_line_total_is_rejected() {
        assertThatThrownBy(() -> create(List.of(packHeader(1, "10.00", Currency.EUR),
                        packComponent(2, 1, true, "100.00", Currency.EUR)),
                totals("110.00", Currency.EUR), Currency.EUR))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("pack header");
    }

    @Test
    @DisplayName("lines that do not match the taxable base are rejected")
    void lines_that_do_not_match_the_taxable_base_are_rejected() {
        assertThatThrownBy(() -> create(List.of(standalone(1, "90.00", Currency.EUR)),
                totals("100.00", Currency.EUR), Currency.EUR))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("lines");
    }

    @Test
    @DisplayName("a taxable base that includes the freight cost is accepted")
    void a_taxable_base_that_includes_the_freight_cost_is_accepted() {
        Amount freight = Amount.create(new BigDecimal("10.00"), Currency.EUR);

        SalesNote note = create(List.of(standalone(1, "100.00", Currency.EUR)),
                totals("110.00", Currency.EUR), Currency.EUR, shippingWithFreight(freight));

        assertThat(note.lines()).hasSize(1);
    }

    @Test
    @DisplayName("a taxable base that does not match the lines nor the freight cost is rejected")
    void a_taxable_base_that_does_not_match_the_lines_nor_the_freight_cost_is_rejected() {
        Amount freight = Amount.create(new BigDecimal("10.00"), Currency.EUR);

        assertThatThrownBy(() -> create(List.of(standalone(1, "100.00", Currency.EUR)),
                totals("115.00", Currency.EUR), Currency.EUR, shippingWithFreight(freight)))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("lines");
    }

    // The bypass constructor is the rehydration path: it tolerates whatever the persistence layer
    // delivered, so a note without lines is built without any validation.
    private static SalesNote bypass(List<SalesNoteLine> lines) {
        return new SalesNote(new SalesNoteId(Exercise.create(2024), NoteNumber.create(15)), BillingSeries.MAIN, null,
                null, null,
                Optional.empty(), null, null, null, null, null, null, null, lines);
    }

    @Test
    @DisplayName("a note without lines is rejected")
    void a_note_without_lines_is_rejected() {
        InvalidSalesNoteValueException exception = catchThrowableOfType(
                () -> create(List.of(), totals("100.00", Currency.EUR), Currency.EUR),
                InvalidSalesNoteValueException.class);

        assertThat(exception).isNotNull();
        assertThat(exception.fieldName()).isEqualTo("lines");
        assertThat(exception.value()).isEqualTo("0");
        assertThat(exception.reason()).isEqualTo("must contain at least one line");
    }

    @Test
    @DisplayName("a note with a null line list is rejected")
    void a_note_with_a_null_line_list_is_rejected() {
        InvalidSalesNoteValueException exception = catchThrowableOfType(
                () -> create(null, totals("100.00", Currency.EUR), Currency.EUR),
                InvalidSalesNoteValueException.class);

        assertThat(exception).isNotNull();
        assertThat(exception.fieldName()).isEqualTo("lines");
        assertThat(exception.reason()).isEqualTo("must contain at least one line");
    }

    @Test
    @DisplayName("the bypass constructor accepts a note without lines")
    void the_bypass_constructor_accepts_a_note_without_lines() {
        SalesNote note = bypass(null);

        assertThat(note.lines()).isEmpty();
    }

    @Test
    @DisplayName("the lines of a note are immutable")
    void the_lines_of_a_note_are_immutable() {
        SalesNote note = create(List.of(standalone(1, "100.00", Currency.EUR)),
                totals("100.00", Currency.EUR), Currency.EUR);

        assertThatThrownBy(() -> note.lines().add(standalone(2, "0.00", Currency.EUR)))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    @DisplayName("the lines of a note cannot be removed")
    void the_lines_of_a_note_cannot_be_removed() {
        SalesNote note = create(List.of(standalone(1, "100.00", Currency.EUR)),
                totals("100.00", Currency.EUR), Currency.EUR);

        assertThatThrownBy(() -> note.lines().remove(0))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    @DisplayName("the lines of a note are a defensive copy of the source list")
    void the_lines_of_a_note_are_a_defensive_copy_of_the_source_list() {
        List<SalesNoteLine> source = new ArrayList<>(List.of(standalone(1, "100.00", Currency.EUR)));

        SalesNote note = create(source, totals("100.00", Currency.EUR), Currency.EUR);
        source.clear();

        assertThat(note.lines()).hasSize(1);
    }
}
