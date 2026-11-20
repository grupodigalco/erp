package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.snapshot;

import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.entities.SalesNoteLine;
import com.digalco.erp.shared.domain.valueobjects.billing.BillingSeries;
import com.digalco.erp.sales.note.domain.valueobjects.Carrier;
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
import com.digalco.erp.sales.note.domain.valueobjects.LineTaxInfo;
import com.digalco.erp.shared.domain.valueobjects.fiscal.NoteNumber;
import com.digalco.erp.sales.note.domain.valueobjects.NoteReference;
import com.digalco.erp.sales.note.domain.valueobjects.ObservationText;
import com.digalco.erp.sales.note.domain.valueobjects.PackageCount;
import com.digalco.erp.shared.domain.valueobjects.quantity.Quantity;
import com.digalco.erp.sales.note.domain.valueobjects.References;
import com.digalco.erp.sales.note.domain.valueobjects.SalesCustomer;
import com.digalco.erp.sales.note.domain.valueobjects.SalesNoteId;
import com.digalco.erp.sales.note.domain.valueobjects.ShippingDetails;
import com.digalco.erp.sales.note.domain.valueobjects.TaxConfiguration;
import com.digalco.erp.sales.note.domain.valueobjects.Tracking;
import com.digalco.erp.sales.note.domain.valueobjects.VatBreakdownLine;
import com.digalco.erp.sales.note.domain.valueobjects.VatExemption;
import com.digalco.erp.sales.note.domain.valueobjects.VatRate;
import com.digalco.erp.sales.note.domain.valueobjects.WarrantyCoverage;
import com.digalco.erp.sales.note.domain.valueobjects.Weight;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteEntityMapper;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteLineEntityMapper;
import com.digalco.erp.shared.application.audit.AuditColumnKey;
import com.digalco.erp.shared.application.audit.AuditColumnKind;
import com.digalco.erp.shared.application.audit.AuditLineSnapshot;
import com.digalco.erp.shared.application.audit.AuditSnapshot;
import com.digalco.erp.shared.domain.valueobjects.address.Address;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;
import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;
import com.digalco.erp.shared.domain.valueobjects.payment.NumberOfPayments;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentIntervalDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethod;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethodName;
import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import com.digalco.erp.shared.domain.valueobjects.temporal.Date;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("SalesNoteAuditSnapshotMapper — the builder of the comparable snapshot of a note")
class SalesNoteAuditSnapshotMapperTest {

    private static final int EXERCISE = 2026;

    private static final int NOTE_NUMBER = 100;

    private static final LocalDate ISSUE_DATE = LocalDate.of(2026, 3, 10);

    private static final String FORPAG_CODE = "G0";

    // The 58 comparable columns of the header, in the order of ADR-040 section 2.6.
    private static final List<AuditColumnKey> HEADER_COLUMNS = List.of(
            AuditColumnKey.EXERCISE, AuditColumnKey.CUSTOMER_CODE, AuditColumnKey.BILLING_SERIES,
            AuditColumnKey.ISSUE_DATE, AuditColumnKey.ENTRY_DATE, AuditColumnKey.ORDER_DATE,
            AuditColumnKey.INVOICE_TYPE, AuditColumnKey.PAYMENT_METHOD,
            AuditColumnKey.NUMBER_OF_PAYMENTS, AuditColumnKey.PAYMENT_PRIORITY,
            AuditColumnKey.FIRST_PAYMENT_DAY, AuditColumnKey.SECOND_PAYMENT_DAY,
            AuditColumnKey.DELIVERY_POSTAL_CODE, AuditColumnKey.CARRIER_CODE,
            AuditColumnKey.SHIPPING_TYPE, AuditColumnKey.SHIPPING_AMOUNT, AuditColumnKey.TRACKING_NUMBER,
            AuditColumnKey.WEB_TRACKING_NUMBER, AuditColumnKey.WEIGHT,
            AuditColumnKey.ORDER_REFERENCE, AuditColumnKey.PUBLIC_OBSERVATIONS,
            AuditColumnKey.INTERNAL_OBSERVATIONS, AuditColumnKey.VAT_REGIME, AuditColumnKey.TAX_RATE_1,
            AuditColumnKey.TAX_RATE_2, AuditColumnKey.TAX_RATE_3, AuditColumnKey.TAX_RATE_4,
            AuditColumnKey.TAX_RATE_5, AuditColumnKey.CURRENCY_CODE, AuditColumnKey.EXCHANGE_RATE,
            AuditColumnKey.TAX_BASE_1, AuditColumnKey.TAX_BASE_2, AuditColumnKey.TAX_BASE_3,
            AuditColumnKey.TAX_BASE_4, AuditColumnKey.TAX_BASE_5,
            AuditColumnKey.TAX_AMOUNT_1, AuditColumnKey.TAX_AMOUNT_2, AuditColumnKey.TAX_AMOUNT_3,
            AuditColumnKey.TAX_AMOUNT_4, AuditColumnKey.TAX_AMOUNT_5, AuditColumnKey.WITHHOLDING_RATE,
            AuditColumnKey.WITHHOLDING_TAX_BASE,
            AuditColumnKey.WITHHOLDING_TAX_AMOUNT, AuditColumnKey.TOTAL_AMOUNT,
            AuditColumnKey.FOREIGN_CURRENCY_TOTAL, AuditColumnKey.FOREIGN_CURRENCY_EXPENSE,
            AuditColumnKey.FOREIGN_CURRENCY_WITHHOLDING_TAX_AMOUNT,
            AuditColumnKey.FOREIGN_CURRENCY_WITHHOLDING_TAX_BASE, AuditColumnKey.FOREIGN_CURRENCY_TAX_BASE_1,
            AuditColumnKey.FOREIGN_CURRENCY_TAX_BASE_2, AuditColumnKey.FOREIGN_CURRENCY_TAX_BASE_3,
            AuditColumnKey.FOREIGN_CURRENCY_TAX_BASE_4, AuditColumnKey.FOREIGN_CURRENCY_TAX_BASE_5,
            AuditColumnKey.FOREIGN_CURRENCY_TAX_AMOUNT_1, AuditColumnKey.FOREIGN_CURRENCY_TAX_AMOUNT_2,
            AuditColumnKey.FOREIGN_CURRENCY_TAX_AMOUNT_3, AuditColumnKey.FOREIGN_CURRENCY_TAX_AMOUNT_4,
            AuditColumnKey.FOREIGN_CURRENCY_TAX_AMOUNT_5);

    // The 17 comparable columns of a line, in the order of ADR-040 section 2.6.
    private static final List<AuditColumnKey> LINE_COLUMNS = List.of(
            AuditColumnKey.LINE_NUMBER, AuditColumnKey.ARTICLE_CODE, AuditColumnKey.LINE_DESCRIPTION,
            AuditColumnKey.LINE_COMMENT, AuditColumnKey.ORDERED_QUANTITY, AuditColumnKey.UNIT_PRICE,
            AuditColumnKey.UNIT_COST, AuditColumnKey.DISCOUNT_PERCENTAGE,
            AuditColumnKey.LINE_SUBTOTAL, AuditColumnKey.LINE_NET_AMOUNT, AuditColumnKey.ARTICLE_VAT_TYPE,
            AuditColumnKey.LINE_ENTRY_DATE, AuditColumnKey.LINE_GUARANTEE_DATE, AuditColumnKey.LINE_WEIGHT,
            AuditColumnKey.SERIAL_NUMBERS, AuditColumnKey.FOREIGN_CURRENCY_UNIT_PRICE,
            AuditColumnKey.FOREIGN_CURRENCY_SUBTOTAL);

    @Test
    @DisplayName("The snapshot carries exactly the 58 comparable columns of the header")
    void snapshot_carries_exactly_the_comparable_columns_of_the_header() {
        AuditSnapshot snapshot = aSnapshot();

        assertThat(snapshot.columns().keySet()).containsExactlyElementsOf(HEADER_COLUMNS);
        assertThat(snapshot.columns()).hasSize(58);
    }

    @Test
    @DisplayName("The snapshot carries the delivery postal code of the header")
    void the_snapshot_carries_the_delivery_postal_code_of_the_header() {
        AuditSnapshot snapshot = aSnapshot();

        assertThat(snapshot.columns()).containsKey(AuditColumnKey.DELIVERY_POSTAL_CODE);
        assertThat(snapshot.columns().get(AuditColumnKey.DELIVERY_POSTAL_CODE).value()).isEqualTo("15010");
    }

    @Test
    @DisplayName("The snapshot carries the payment method code of the header")
    void the_snapshot_carries_the_payment_method_code_of_the_header() {
        AuditSnapshot snapshot = aSnapshot();

        assertThat(snapshot.columns()).containsKey(AuditColumnKey.PAYMENT_METHOD);
        assertThat(snapshot.columns().get(AuditColumnKey.PAYMENT_METHOD).value()).isEqualTo(FORPAG_CODE);
    }

    @Test
    @DisplayName("The delivery postal code of the header is compared exactly")
    void the_delivery_postal_code_of_the_header_is_compared_exactly() {
        AuditSnapshot snapshot = aSnapshot();

        assertThat(snapshot.columns()).containsKey(AuditColumnKey.DELIVERY_POSTAL_CODE);
        assertThat(snapshot.columns().get(AuditColumnKey.DELIVERY_POSTAL_CODE).kind())
                .isEqualTo(AuditColumnKind.EXACT);
    }

    @Test
    @DisplayName("The payment method code of the header is compared exactly")
    void the_payment_method_code_of_the_header_is_compared_exactly() {
        AuditSnapshot snapshot = aSnapshot();

        assertThat(snapshot.columns()).containsKey(AuditColumnKey.PAYMENT_METHOD);
        assertThat(snapshot.columns().get(AuditColumnKey.PAYMENT_METHOD).kind())
                .isEqualTo(AuditColumnKind.EXACT);
    }

    @Test
    @DisplayName("The snapshot carries exactly the 17 comparable columns of every line")
    void snapshot_carries_exactly_the_comparable_columns_of_every_line() {
        AuditSnapshot snapshot = aSnapshot();

        assertThat(snapshot.lines()).hasSize(1);
        AuditLineSnapshot line = snapshot.lines().get(0);
        assertThat(line.columns().keySet()).containsExactlyElementsOf(LINE_COLUMNS);
        assertThat(line.columns()).hasSize(17);
        assertThat(line.lineNumber()).isEqualTo(1);
    }

    @Test
    @DisplayName("Only the columns whose difference may not mean a divergence are truncatable")
    void only_the_columns_with_an_ambiguous_difference_are_truncatable() {
        AuditSnapshot snapshot = aSnapshot();

        assertThat(snapshot.columns().get(AuditColumnKey.ORDER_REFERENCE).kind()).isEqualTo(AuditColumnKind.TRUNCATABLE);
        assertThat(snapshot.columns().get(AuditColumnKey.SHIPPING_TYPE).kind()).isEqualTo(AuditColumnKind.TRUNCATABLE);
        assertThat(snapshot.columns().get(AuditColumnKey.TRACKING_NUMBER).kind()).isEqualTo(AuditColumnKind.TRUNCATABLE);
        assertThat(snapshot.columns().get(AuditColumnKey.WEB_TRACKING_NUMBER).kind()).isEqualTo(AuditColumnKind.TRUNCATABLE);
        assertThat(snapshot.lines().get(0).columns().get(AuditColumnKey.LINE_DESCRIPTION).kind())
                .isEqualTo(AuditColumnKind.TRUNCATABLE);
        // A row written before the hierarchy feature holds the parent article code instead of
        // the envelope, and that difference is ambiguous, so it is a warning and not an error.
        assertThat(snapshot.lines().get(0).columns().get(AuditColumnKey.LINE_COMMENT).kind())
                .isEqualTo(AuditColumnKind.TRUNCATABLE);
        assertThat(snapshot.columns().get(AuditColumnKey.SHIPPING_AMOUNT).kind()).isEqualTo(AuditColumnKind.EXACT);
        assertThat(snapshot.columns().get(AuditColumnKey.CUSTOMER_CODE).kind()).isEqualTo(AuditColumnKind.EXACT);
        assertThat(snapshot.columns().get(AuditColumnKey.TOTAL_AMOUNT).kind()).isEqualTo(AuditColumnKind.EXACT);
        assertThat(snapshot.lines().get(0).columns().get(AuditColumnKey.UNIT_PRICE).kind()).isEqualTo(AuditColumnKind.EXACT);
    }

    @Test
    @DisplayName("The amounts of the header are rendered at scale six")
    void the_amounts_of_the_header_are_rendered_at_scale_six() {
        AuditSnapshot snapshot = aSnapshot();

        assertThat(snapshot.columns().get(AuditColumnKey.TOTAL_AMOUNT).value()).matches("-?\\d+\\.\\d{6}");
        assertThat(snapshot.columns().get(AuditColumnKey.TAX_BASE_1).value()).matches("-?\\d+\\.\\d{6}");
        assertThat(snapshot.columns().get(AuditColumnKey.SHIPPING_AMOUNT).value()).matches("-?\\d+\\.\\d{6}");
        assertThat(snapshot.columns().get(AuditColumnKey.WEIGHT).value()).matches("-?\\d+\\.\\d{6}");
        assertThat(snapshot.columns().get(AuditColumnKey.FOREIGN_CURRENCY_TAX_BASE_1).value()).matches("-?\\d+\\.\\d{6}");
        assertThat(snapshot.columns().get(AuditColumnKey.WITHHOLDING_TAX_AMOUNT).value()).matches("-?\\d+\\.\\d{6}");
    }

    @Test
    @DisplayName("The amounts of a line are rendered at scale six")
    void the_amounts_of_a_line_are_rendered_at_scale_six() {
        Map<AuditColumnKey, String> columns = aSnapshot().lines().get(0).columns().entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, entry -> entry.getValue().value()));

        assertThat(columns.get(AuditColumnKey.ORDERED_QUANTITY)).matches("-?\\d+\\.\\d{6}");
        assertThat(columns.get(AuditColumnKey.UNIT_PRICE)).matches("-?\\d+\\.\\d{6}");
        assertThat(columns.get(AuditColumnKey.UNIT_COST)).matches("-?\\d+\\.\\d{6}");
        assertThat(columns.get(AuditColumnKey.LINE_SUBTOTAL)).matches("-?\\d+\\.\\d{6}");
        assertThat(columns.get(AuditColumnKey.LINE_NET_AMOUNT)).matches("-?\\d+\\.\\d{6}");
        assertThat(columns.get(AuditColumnKey.LINE_WEIGHT)).matches("-?\\d+\\.\\d{6}");
        assertThat(columns.get(AuditColumnKey.FOREIGN_CURRENCY_UNIT_PRICE)).matches("-?\\d+\\.\\d{6}");
        assertThat(columns.get(AuditColumnKey.FOREIGN_CURRENCY_SUBTOTAL)).matches("-?\\d+\\.\\d{6}");
    }

    @Test
    @DisplayName("The VAT rates are rendered at scale three")
    void the_vat_rates_are_rendered_at_scale_three() {
        AuditSnapshot snapshot = aSnapshot();

        assertThat(snapshot.columns().get(AuditColumnKey.TAX_RATE_1).value()).matches("-?\\d+\\.\\d{3}");
        assertThat(snapshot.columns().get(AuditColumnKey.TAX_RATE_2).value()).matches("-?\\d+\\.\\d{3}");
        assertThat(snapshot.columns().get(AuditColumnKey.TAX_RATE_3).value()).matches("-?\\d+\\.\\d{3}");
        assertThat(snapshot.columns().get(AuditColumnKey.TAX_RATE_4).value()).matches("-?\\d+\\.\\d{3}");
        assertThat(snapshot.columns().get(AuditColumnKey.TAX_RATE_5).value()).matches("-?\\d+\\.\\d{3}");
    }

    @Test
    @DisplayName("The withholding rate is rendered at scale two")
    void the_withholding_rate_is_rendered_at_scale_two() {
        AuditSnapshot snapshot = aSnapshot();

        assertThat(snapshot.columns().get(AuditColumnKey.WITHHOLDING_RATE).value()).matches("-?\\d+\\.\\d{2}");
    }

    @Test
    @DisplayName("The exchange rate is rendered at scale eight")
    void the_exchange_rate_is_rendered_at_scale_eight() {
        AuditSnapshot snapshot = aSnapshot();

        assertThat(snapshot.columns().get(AuditColumnKey.EXCHANGE_RATE).value()).matches("-?\\d+\\.\\d{8}");
    }

    @Test
    @DisplayName("The discount percentage of a line is rendered at scale two")
    void the_discount_percentage_of_a_line_is_rendered_at_scale_two() {
        AuditSnapshot snapshot = aSnapshot();

        assertThat(snapshot.lines().get(0).columns().get(AuditColumnKey.DISCOUNT_PERCENTAGE).value()).matches("-?\\d+\\.\\d{2}");
    }

    @Test
    @DisplayName("The dates are rendered as the day they belong to")
    void the_dates_are_rendered_as_the_day_they_belong_to() {
        AuditSnapshot snapshot = aSnapshot();

        assertThat(snapshot.columns().get(AuditColumnKey.ISSUE_DATE).value()).isEqualTo("2026-03-10");
        assertThat(snapshot.columns().get(AuditColumnKey.ENTRY_DATE).value()).isEqualTo("2026-03-10");
        assertThat(snapshot.columns().get(AuditColumnKey.ORDER_DATE).value()).isEqualTo("2026-03-10");
        assertThat(snapshot.lines().get(0).columns().get(AuditColumnKey.LINE_ENTRY_DATE).value()).isEqualTo("2026-03-10");
        assertThat(snapshot.lines().get(0).columns().get(AuditColumnKey.LINE_GUARANTEE_DATE).value()).isEqualTo("2026-03-10");
    }

    @Test
    @DisplayName("The serial numbers are rendered as a sorted set, whatever the delimiter and the order")
    void the_serial_numbers_are_rendered_as_a_sorted_set() {
        SalesNoteLineEntity first = aStoredLine();
        first.getTraceability().setSerie("GM0SBQHB,GM0SB3AQ");
        SalesNoteLineEntity second = aStoredLine();
        second.getTraceability().setSerie("GM0SB3AQ ; GM0SBQHB");

        String firstValue = valueOfLine(first, AuditColumnKey.SERIAL_NUMBERS);
        String secondValue = valueOfLine(second, AuditColumnKey.SERIAL_NUMBERS);

        assertThat(firstValue).isEqualTo("GM0SB3AQ,GM0SBQHB");
        assertThat(secondValue).isEqualTo(firstValue);
    }

    @Test
    @DisplayName("The comment is rendered as the decoded envelope, whatever the encoding")
    void the_comment_is_rendered_as_the_decoded_envelope() {
        SalesNoteLineEntity first = aStoredLine();
        first.getItem().setComentar("{\"role\":\"PACK_COMPONENT\",\"parentLineNumber\":1,\"mainComponent\":true}");
        SalesNoteLineEntity second = aStoredLine();
        second.getItem().setComentar("{ \"mainComponent\" : true , \"parentLineNumber\" : 1 , \"role\" : "
                + "\"PACK_COMPONENT\" }");

        String firstValue = valueOfLine(first, AuditColumnKey.LINE_COMMENT);
        String secondValue = valueOfLine(second, AuditColumnKey.LINE_COMMENT);

        assertThat(firstValue).isEqualTo(secondValue);
        assertThat(firstValue).contains("PACK_COMPONENT").contains("1").contains("true");
    }

    @Test
    @DisplayName("A comment that is not an envelope falls back to its raw text")
    void a_comment_that_is_not_an_envelope_falls_back_to_its_raw_text() {
        SalesNoteLineEntity line = aStoredLine();
        line.getItem().setComentar("free text of the legacy row");

        assertThat(valueOfLine(line, AuditColumnKey.LINE_COMMENT)).isEqualTo("free text of the legacy row");
    }

    @Test
    @DisplayName("The document key carries the exercise as the ERP stores it")
    void the_document_key_carries_the_stored_two_digit_exercise() {
        AuditSnapshot snapshot = aSnapshot();

        assertThat(snapshot.documentKey()).isEqualTo("26/000100");
    }

    @Test
    @DisplayName("An absent value is rendered as the string null")
    void an_absent_value_is_rendered_as_the_string_null() {
        SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aNote(), FORPAG_CODE, 0L);
        entity.getReferences().setSuped(null);
        entity.getShipping().setTracking(null);
        entity.getTotals().setTotfac(null);

        AuditSnapshot snapshot = SalesNoteAuditSnapshotMapper.toSnapshot(entity, List.of());

        assertThat(snapshot.columns().get(AuditColumnKey.ORDER_REFERENCE).value()).isEqualTo("null");
        assertThat(snapshot.columns().get(AuditColumnKey.TRACKING_NUMBER).value()).isEqualTo("null");
        assertThat(snapshot.columns().get(AuditColumnKey.TOTAL_AMOUNT).value()).isEqualTo("null");
    }

    private AuditSnapshot aSnapshot() {
        SalesNote note = aNote();
        SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(note, FORPAG_CODE, 0L);
        SalesNoteLineEntity line = SalesNoteLineEntityMapper.toEntity(note.lines().get(0), note, 0);
        return SalesNoteAuditSnapshotMapper.toSnapshot(entity, List.of(line));
    }

    private SalesNoteLineEntity aStoredLine() {
        SalesNote note = aNote();
        SalesNoteLineEntity line = SalesNoteLineEntityMapper.toEntity(note.lines().get(0), note, 0);
        line.getIdentification().setNumlin(1);
        return line;
    }

    private String valueOfLine(SalesNoteLineEntity line, AuditColumnKey column) {
        return SalesNoteAuditSnapshotMapper.toSnapshot(SalesNoteEntityMapper.toEntity(aNote(), FORPAG_CODE, 0L),
                List.of(line)).lines().get(0).columns().get(column).value();
    }

    // A real note: the aggregate is never mocked, because its invariants are part of what the
    // builder has to reproduce.
    private static SalesNote aNote() {
        Currency currency = Currency.EUR;
        SalesNoteLine line = SalesNoteLine.create(
                LineHierarchy.standalone(LineNumber.create(1)),
                ProductSku.create("SKU-1"),
                LineDescription.create("Description 1"),
                Weight.create(new BigDecimal("1.000")),
                null,
                Quantity.create(BigDecimal.ONE),
                WarrantyCoverage.none(),
                LineCommercialPricing.create(amount("60.00", currency), amount("100.00", currency),
                        LineDiscount.none(), Quantity.create(BigDecimal.ONE)),
                LineTaxInfo.create(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00"))),
                List.of(),
                List.of());
        DocumentTotals totals = DocumentTotals.create(
                amount("100.00", currency),
                amount("21.00", currency),
                amount("0.00", currency),
                amount("121.00", currency),
                List.of(VatBreakdownLine.create(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00")),
                        amount("100.00", currency), amount("21.00", currency), amount("121.00", currency))));
        TaxConfiguration taxConfiguration = TaxConfiguration.create(VatRegime.of("RE"), VatExemption.NONE,
                DocumentVatRates.create(Map.of(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00")))),
                null);
        return SalesNote.create(SalesNoteId.create(Exercise.create(EXERCISE), NoteNumber.create(NOTE_NUMBER)),
                BillingSeries.MAIN,
                DocumentDates.create(Date.of(ISSUE_DATE), Date.of(ISSUE_DATE), Date.of(ISSUE_DATE)),
                References.create(NoteReference.create("ORDER-1"), NoteReference.create("12345"),
                        NoteReference.create("WEB-1")),
                SalesCustomer.create(Code.create(42), TradeName.create("GRUPO DIGALCO")), null,
                PaymentMethod.create(PaymentMethodName.create("Transfer"), PaymentDays.of(List.of(10, 20)),
                        PaymentIntervalDays.create(30), NumberOfPayments.create(2)),
                BillingType.MONTHLY, taxConfiguration, totals,
                ShippingDetails.create( TransportType.PAID,
                        Address.create("CALLE", "Principal", "1", null, null, "A Coruña", "15010", "A Coruña", "ES", "España"),
                        Carrier.create(Code.create(7), ShippingServiceName.create("SEUR")), PackageCount.create(2),
                        Weight.create(new BigDecimal("2.500")),
                        Tracking.create("TRK-123", "https://tracking.example.com/1"), null),
                DocumentObservations.create(ObservationText.create("public observation"),
                        ObservationText.create("internal observation")),
                DocumentCurrency.euro(), List.of(line));
    }

    private static Amount amount(String value, Currency currency) {
        return Amount.create(new BigDecimal(value), currency);
    }
}
