package com.digalco.erp.sales.note.domain.entities;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import com.digalco.erp.sales.note.domain.valueobjects.BillingSeries;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentCurrency;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentDates;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentObservations;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentTotals;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentVatRates;
import com.digalco.erp.sales.note.domain.valueobjects.LineCommercialPricing;
import com.digalco.erp.sales.note.domain.valueobjects.LineDescription;
import com.digalco.erp.sales.note.domain.valueobjects.LineDiscount;
import com.digalco.erp.sales.note.domain.valueobjects.LineHierarchy;
import com.digalco.erp.sales.note.domain.valueobjects.LineNumber;
import com.digalco.erp.sales.note.domain.valueobjects.LineTaxInfo;
import com.digalco.erp.sales.note.domain.valueobjects.NoteNumber;
import com.digalco.erp.sales.note.domain.valueobjects.Quantity;
import com.digalco.erp.sales.note.domain.valueobjects.References;
import com.digalco.erp.sales.note.domain.valueobjects.SalesCustomer;
import com.digalco.erp.sales.note.domain.valueobjects.SalesNoteId;
import com.digalco.erp.sales.note.domain.valueobjects.TaxConfiguration;
import com.digalco.erp.sales.note.domain.valueobjects.VatBreakdownLine;
import com.digalco.erp.sales.note.domain.valueobjects.VatExemption;
import com.digalco.erp.sales.note.domain.valueobjects.VatRate;
import com.digalco.erp.sales.note.domain.valueobjects.WarrantyCoverage;
import com.digalco.erp.sales.note.domain.valueobjects.Weight;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;
import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("SalesNote quantity sign (the sign of a line quantity belongs to the billing series)")
class SalesNoteQuantitySignTest {

    private static final Currency DOCUMENT_CURRENCY = Currency.EUR;

    private static final BigDecimal LINE_TOTAL = new BigDecimal("100.00");

    private static final BigDecimal TAX = new BigDecimal("21.00");

    @Test
    @DisplayName("a main document rejects a line with a negative quantity")
    void a_main_document_rejects_a_line_with_a_negative_quantity() {
        assertThatThrownBy(() -> create(BillingSeries.MAIN))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must not be negative");
    }

    @Test
    @DisplayName("a reverse charge document rejects a line with a negative quantity")
    void a_reverse_charge_document_rejects_a_line_with_a_negative_quantity() {
        assertThatThrownBy(() -> create(BillingSeries.REVERSE_CHARGE))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must not be negative");
    }

    @Test
    @DisplayName("a rectifying document accepts a line with a negative quantity")
    void a_rectifying_document_accepts_a_line_with_a_negative_quantity() {
        assertThatCode(() -> create(BillingSeries.RECTIFYING)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("the bypass constructor tolerates a line with a negative quantity")
    void the_bypass_constructor_tolerates_a_line_with_a_negative_quantity() {
        assertThatCode(() -> bypass()).doesNotThrowAnyException();
    }

    private static SalesNote create(BillingSeries series) {
        return SalesNote.create(SalesNoteId.create(Exercise.create(2024), NoteNumber.create(15)), series,
                DocumentDates.create(null, null, com.digalco.erp.shared.domain.valueobjects.temporal.Date.of(
                        LocalDate.of(2024, 1, 15))),
                References.empty(),
                SalesCustomer.create(Code.create(7), TradeName.create("Acme")),
                null, null, BillingType.MONTHLY, taxConfiguration(), totals(), null, DocumentObservations.empty(),
                DocumentCurrency.euro(), lines());
    }

    private static SalesNote bypass() {
        return new SalesNote(SalesNoteId.create(Exercise.create(2024), NoteNumber.create(15)),
                BillingSeries.MAIN,
                DocumentDates.create(null, null, com.digalco.erp.shared.domain.valueobjects.temporal.Date.of(
                        LocalDate.of(2024, 1, 15))),
                References.empty(),
                SalesCustomer.create(Code.create(7), TradeName.create("Acme")),
                Optional.empty(), null, BillingType.MONTHLY, taxConfiguration(), totals(), null,
                DocumentObservations.empty(), DocumentCurrency.euro(), lines());
    }

    private static TaxConfiguration taxConfiguration() {
        return TaxConfiguration.create(VatRegime.of("ES"), VatExemption.NONE,
                DocumentVatRates.create(new LinkedHashMap<>()), null);
    }

    // The line carries a negative quantity, which is the sign of a rectifying note. Its pricing is
    // built with a positive quantity because the amount of a line is never negative.
    private static List<SalesNoteLine> lines() {
        Quantity quantity = Quantity.create(new BigDecimal("-1"));
        SalesNoteLine line = SalesNoteLine.create(
                LineHierarchy.standalone(LineNumber.create(1)),
                ProductSku.create("SKU-001"),
                LineDescription.create("Router WiFi 6"),
                Weight.ZERO,
                null,
                quantity,
                WarrantyCoverage.none(),
                LineCommercialPricing.create(Amount.create(new BigDecimal("0.00"), DOCUMENT_CURRENCY),
                        Amount.create(LINE_TOTAL, DOCUMENT_CURRENCY), LineDiscount.none(),
                        Quantity.create(new BigDecimal("1"))),
                LineTaxInfo.create(ProductVatType.STANDARD, VatRate.create(TAX)),
                List.of(), List.of());
        return List.of(line);
    }

    private static DocumentTotals totals() {
        BigDecimal tax = LINE_TOTAL.multiply(new BigDecimal("0.21")).setScale(2, java.math.RoundingMode.HALF_UP);
        VatBreakdownLine line = VatBreakdownLine.create(ProductVatType.STANDARD, VatRate.create(TAX),
                Amount.create(LINE_TOTAL, DOCUMENT_CURRENCY),
                Amount.create(tax, DOCUMENT_CURRENCY),
                Amount.create(LINE_TOTAL.add(tax), DOCUMENT_CURRENCY));
        return DocumentTotals.create(Amount.create(LINE_TOTAL, DOCUMENT_CURRENCY),
                Amount.create(tax, DOCUMENT_CURRENCY), Amount.create(new BigDecimal("0.00"), DOCUMENT_CURRENCY),
                Amount.create(LINE_TOTAL.add(tax), DOCUMENT_CURRENCY), List.of(line));
    }
}
