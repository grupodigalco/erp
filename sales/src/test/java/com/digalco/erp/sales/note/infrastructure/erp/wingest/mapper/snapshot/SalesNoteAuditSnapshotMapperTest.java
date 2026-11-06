package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.snapshot;

import com.digalco.erp.sales.note.application.usecase.AuditColumnKind;
import com.digalco.erp.sales.note.application.usecase.SalesNoteAuditSnapshot;
import com.digalco.erp.sales.note.application.usecase.SalesNoteLineAuditSnapshot;
import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.entities.SalesNoteLine;
import com.digalco.erp.sales.note.domain.valueobjects.BillingSeries;
import com.digalco.erp.sales.note.domain.valueobjects.Carrier;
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
import com.digalco.erp.sales.note.domain.valueobjects.NoteReference;
import com.digalco.erp.sales.note.domain.valueobjects.PackageCount;
import com.digalco.erp.sales.note.domain.valueobjects.Quantity;
import com.digalco.erp.sales.note.domain.valueobjects.References;
import com.digalco.erp.sales.note.domain.valueobjects.SalesCustomer;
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
import com.digalco.erp.shared.domain.valueobjects.text.ObservationText;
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

    // The 56 comparable columns of the header, in the order of ADR-040 section 2.6.
    private static final List<String> HEADER_COLUMNS = List.of(
            "EJEALB", "CODCLI", "SERFAC", "FECALB", "FECENT", "FECPED", "TIPFAC", "NUMPAG", "PRIPAG",
            "DIAPAG1", "DIAPAG2", "CODTRA", "TIPPOR", "IMPPOR", "TRACKING", "WEBTRACKING", "PESO",
            "SUPED", "OBSERVA", "OBSINT", "REGIVA", "TPCIVA1", "TPCIVA2", "TPCIVA3", "TPCIVA4",
            "TPCIVA5", "CODDIV", "ULTVAL", "IMPBAS1", "IMPBAS2", "IMPBAS3", "IMPBAS4", "IMPBAS5",
            "IMPIVA1", "IMPIVA2", "IMPIVA3", "IMPIVA4", "IMPIVA5", "TANIRPF", "IMPBASIRPF",
            "IMPIRPF", "TOTFAC", "TOTDIV", "GASFINDIV", "IMPIRPFDIV", "IBIRPFDIV", "IMPBAS1DIV",
            "IMPBAS2DIV", "IMPBAS3DIV", "IMPBAS4DIV", "IMPBAS5DIV", "IMPIVA1DIV", "IMPIVA2DIV",
            "IMPIVA3DIV", "IMPIVA4DIV", "IMPIVA5DIV");

    // The 17 comparable columns of a line, in the order of ADR-040 section 2.6.
    private static final List<String> LINE_COLUMNS = List.of(
            "NUMLIN", "CODART", "DESMOD", "COMENTAR", "CANPED", "PREVEN", "PRECOS", "TANDTO",
            "SUBTOT", "NETO", "TIPIVAART", "FECENT", "FECGAR", "PESO", "SERIE", "PREDIV", "SUBTOTDIV");

    @Test
    @DisplayName("The snapshot carries exactly the 56 comparable columns of the header")
    void snapshot_carries_exactly_the_comparable_columns_of_the_header() {
        SalesNoteAuditSnapshot snapshot = aSnapshot();

        assertThat(snapshot.columns().keySet()).containsExactlyElementsOf(HEADER_COLUMNS);
        assertThat(snapshot.columns()).hasSize(56);
    }

    @Test
    @DisplayName("The snapshot carries exactly the 17 comparable columns of every line")
    void snapshot_carries_exactly_the_comparable_columns_of_every_line() {
        SalesNoteAuditSnapshot snapshot = aSnapshot();

        assertThat(snapshot.lines()).hasSize(1);
        SalesNoteLineAuditSnapshot line = snapshot.lines().get(0);
        assertThat(line.columns().keySet()).containsExactlyElementsOf(LINE_COLUMNS);
        assertThat(line.columns()).hasSize(17);
        assertThat(line.lineNumber()).isEqualTo(1);
    }

    @Test
    @DisplayName("Only the columns whose difference may not mean a divergence are truncatable")
    void only_the_columns_with_an_ambiguous_difference_are_truncatable() {
        SalesNoteAuditSnapshot snapshot = aSnapshot();

        assertThat(snapshot.columns().get("SUPED").kind()).isEqualTo(AuditColumnKind.TRUNCATABLE);
        assertThat(snapshot.columns().get("TIPPOR").kind()).isEqualTo(AuditColumnKind.TRUNCATABLE);
        assertThat(snapshot.columns().get("TRACKING").kind()).isEqualTo(AuditColumnKind.TRUNCATABLE);
        assertThat(snapshot.columns().get("WEBTRACKING").kind()).isEqualTo(AuditColumnKind.TRUNCATABLE);
        assertThat(snapshot.lines().get(0).columns().get("DESMOD").kind())
                .isEqualTo(AuditColumnKind.TRUNCATABLE);
        // A row written before the hierarchy feature holds the parent CODART instead of the
        // envelope, and that difference is ambiguous, so it is a warning and not an error.
        assertThat(snapshot.lines().get(0).columns().get("COMENTAR").kind())
                .isEqualTo(AuditColumnKind.TRUNCATABLE);
        assertThat(snapshot.columns().get("IMPPOR").kind()).isEqualTo(AuditColumnKind.EXACT);
        assertThat(snapshot.columns().get("CODCLI").kind()).isEqualTo(AuditColumnKind.EXACT);
        assertThat(snapshot.columns().get("TOTFAC").kind()).isEqualTo(AuditColumnKind.EXACT);
        assertThat(snapshot.lines().get(0).columns().get("PREVEN").kind()).isEqualTo(AuditColumnKind.EXACT);
    }

    @Test
    @DisplayName("The amounts of the header are rendered at scale six")
    void the_amounts_of_the_header_are_rendered_at_scale_six() {
        SalesNoteAuditSnapshot snapshot = aSnapshot();

        assertThat(snapshot.columns().get("TOTFAC").value()).matches("-?\\d+\\.\\d{6}");
        assertThat(snapshot.columns().get("IMPBAS1").value()).matches("-?\\d+\\.\\d{6}");
        assertThat(snapshot.columns().get("IMPPOR").value()).matches("-?\\d+\\.\\d{6}");
        assertThat(snapshot.columns().get("PESO").value()).matches("-?\\d+\\.\\d{6}");
        assertThat(snapshot.columns().get("IMPBAS1DIV").value()).matches("-?\\d+\\.\\d{6}");
        assertThat(snapshot.columns().get("IMPIRPF").value()).matches("-?\\d+\\.\\d{6}");
    }

    @Test
    @DisplayName("The amounts of a line are rendered at scale six")
    void the_amounts_of_a_line_are_rendered_at_scale_six() {
        Map<String, String> columns = aSnapshot().lines().get(0).columns().entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, entry -> entry.getValue().value()));

        assertThat(columns.get("CANPED")).matches("-?\\d+\\.\\d{6}");
        assertThat(columns.get("PREVEN")).matches("-?\\d+\\.\\d{6}");
        assertThat(columns.get("PRECOS")).matches("-?\\d+\\.\\d{6}");
        assertThat(columns.get("SUBTOT")).matches("-?\\d+\\.\\d{6}");
        assertThat(columns.get("NETO")).matches("-?\\d+\\.\\d{6}");
        assertThat(columns.get("PESO")).matches("-?\\d+\\.\\d{6}");
        assertThat(columns.get("PREDIV")).matches("-?\\d+\\.\\d{6}");
        assertThat(columns.get("SUBTOTDIV")).matches("-?\\d+\\.\\d{6}");
    }

    @Test
    @DisplayName("The VAT rates are rendered at scale three")
    void the_vat_rates_are_rendered_at_scale_three() {
        SalesNoteAuditSnapshot snapshot = aSnapshot();

        assertThat(snapshot.columns().get("TPCIVA1").value()).matches("-?\\d+\\.\\d{3}");
        assertThat(snapshot.columns().get("TPCIVA2").value()).matches("-?\\d+\\.\\d{3}");
        assertThat(snapshot.columns().get("TPCIVA3").value()).matches("-?\\d+\\.\\d{3}");
        assertThat(snapshot.columns().get("TPCIVA4").value()).matches("-?\\d+\\.\\d{3}");
        assertThat(snapshot.columns().get("TPCIVA5").value()).matches("-?\\d+\\.\\d{3}");
    }

    @Test
    @DisplayName("The withholding rate is rendered at scale two")
    void the_withholding_rate_is_rendered_at_scale_two() {
        SalesNoteAuditSnapshot snapshot = aSnapshot();

        assertThat(snapshot.columns().get("TANIRPF").value()).matches("-?\\d+\\.\\d{2}");
    }

    @Test
    @DisplayName("The exchange rate is rendered at scale eight")
    void the_exchange_rate_is_rendered_at_scale_eight() {
        SalesNoteAuditSnapshot snapshot = aSnapshot();

        assertThat(snapshot.columns().get("ULTVAL").value()).matches("-?\\d+\\.\\d{8}");
    }

    @Test
    @DisplayName("The discount percentage of a line is rendered at scale two")
    void the_discount_percentage_of_a_line_is_rendered_at_scale_two() {
        SalesNoteAuditSnapshot snapshot = aSnapshot();

        assertThat(snapshot.lines().get(0).columns().get("TANDTO").value()).matches("-?\\d+\\.\\d{2}");
    }

    @Test
    @DisplayName("The dates are rendered as the day they belong to")
    void the_dates_are_rendered_as_the_day_they_belong_to() {
        SalesNoteAuditSnapshot snapshot = aSnapshot();

        assertThat(snapshot.columns().get("FECALB").value()).isEqualTo("2026-03-10");
        assertThat(snapshot.columns().get("FECENT").value()).isEqualTo("2026-03-10");
        assertThat(snapshot.columns().get("FECPED").value()).isEqualTo("2026-03-10");
        assertThat(snapshot.lines().get(0).columns().get("FECENT").value()).isEqualTo("2026-03-10");
        assertThat(snapshot.lines().get(0).columns().get("FECGAR").value()).isEqualTo("2026-03-10");
    }

    @Test
    @DisplayName("The serial numbers are rendered as a sorted set, whatever the delimiter and the order")
    void the_serial_numbers_are_rendered_as_a_sorted_set() {
        SalesNoteLineEntity first = aStoredLine();
        first.getTraceability().setSerie("GM0SBQHB,GM0SB3AQ");
        SalesNoteLineEntity second = aStoredLine();
        second.getTraceability().setSerie("GM0SB3AQ ; GM0SBQHB");

        String firstValue = valueOfLine(first, "SERIE");
        String secondValue = valueOfLine(second, "SERIE");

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

        String firstValue = valueOfLine(first, "COMENTAR");
        String secondValue = valueOfLine(second, "COMENTAR");

        assertThat(firstValue).isEqualTo(secondValue);
        assertThat(firstValue).contains("PACK_COMPONENT").contains("1").contains("true");
    }

    @Test
    @DisplayName("A comment that is not an envelope falls back to its raw text")
    void a_comment_that_is_not_an_envelope_falls_back_to_its_raw_text() {
        SalesNoteLineEntity line = aStoredLine();
        line.getItem().setComentar("free text of the legacy row");

        assertThat(valueOfLine(line, "COMENTAR")).isEqualTo("free text of the legacy row");
    }

    @Test
    @DisplayName("The document key carries the exercise as the ERP stores it")
    void the_document_key_carries_the_stored_two_digit_exercise() {
        SalesNoteAuditSnapshot snapshot = aSnapshot();

        assertThat(snapshot.documentKey()).isEqualTo("26/000100");
    }

    @Test
    @DisplayName("An absent value is rendered as the string null")
    void an_absent_value_is_rendered_as_the_string_null() {
        SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(aNote(), FORPAG_CODE, 0L);
        entity.getReferences().setSuped(null);
        entity.getShipping().setTracking(null);
        entity.getTotals().setTotfac(null);

        SalesNoteAuditSnapshot snapshot = SalesNoteAuditSnapshotMapper.toSnapshot(entity, List.of());

        assertThat(snapshot.columns().get("SUPED").value()).isEqualTo("null");
        assertThat(snapshot.columns().get("TRACKING").value()).isEqualTo("null");
        assertThat(snapshot.columns().get("TOTFAC").value()).isEqualTo("null");
    }

    private SalesNoteAuditSnapshot aSnapshot() {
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

    private String valueOfLine(SalesNoteLineEntity line, String column) {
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
        return SalesNote.create(
                Exercise.create(EXERCISE),
                BillingSeries.MAIN,
                NoteNumber.create(NOTE_NUMBER),
                DocumentDates.create(Date.of(ISSUE_DATE), Date.of(ISSUE_DATE), Date.of(ISSUE_DATE)),
                References.create(NoteReference.create("ORDER-1"), NoteReference.create("12345"),
                        NoteReference.create("WEB-1")),
                SalesCustomer.create(Code.create(42), TradeName.create("GRUPO DIGALCO")),
                null,
                PaymentMethod.create(PaymentMethodName.create("Transfer"), PaymentDays.of(List.of(10, 20)),
                        PaymentIntervalDays.create(30), NumberOfPayments.create(2)),
                BillingType.MONTHLY,
                taxConfiguration,
                totals,
                ShippingDetails.create(
                        TransportType.PAID,
                        Address.create("CALLE", "Principal", "1", null, null, "A Coruña", "15010", "A Coruña",
                                "ES", "España"),
                        Carrier.create(Code.create(7), ShippingServiceName.create("SEUR")),
                        PackageCount.create(2),
                        Weight.create(new BigDecimal("2.500")),
                        Tracking.create("TRK-123", "https://tracking.example.com/1"),
                        null),
                DocumentObservations.create(ObservationText.create("public observation"),
                        ObservationText.create("internal observation")),
                DocumentCurrency.euro(),
                List.of(line));
    }

    private static Amount amount(String value, Currency currency) {
        return Amount.create(new BigDecimal(value), currency);
    }
}
