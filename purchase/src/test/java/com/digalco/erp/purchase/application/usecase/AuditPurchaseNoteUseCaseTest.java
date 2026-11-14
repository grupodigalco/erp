package com.digalco.erp.purchase.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.digalco.erp.purchase.application.dto.PurchaseNoteCommand;
import com.digalco.erp.purchase.application.ports.ErpPurchaseNoteAuditGateway;
import com.digalco.erp.purchase.application.ports.ErpPurchasePaymentMethodReferenceGateway;
import com.digalco.erp.purchase.application.PurchaseNoteCommandFixtures;
import com.digalco.erp.shared.domain.valueobjects.money.InvalidAmountException;
import com.digalco.erp.shared.domain.valueobjects.fiscal.NoteNumber;
import com.digalco.erp.shared.application.audit.AuditColumn;
import com.digalco.erp.shared.application.audit.AuditColumnKey;
import com.digalco.erp.shared.application.audit.AuditColumnKind;
import com.digalco.erp.shared.application.audit.AuditDiscrepancyCode;
import com.digalco.erp.shared.application.audit.AuditDiscrepancyScope;
import com.digalco.erp.shared.application.audit.AuditDiscrepancySeverity;
import com.digalco.erp.shared.application.audit.AuditLineSnapshot;
import com.digalco.erp.shared.application.audit.AuditSnapshot;
import com.digalco.erp.shared.application.audit.http.AuditDiscrepancyDto;
import com.digalco.erp.shared.application.audit.http.AuditResultDto;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

@DisplayName("AuditPurchaseNoteUseCase (RF-8d purchase note consistency audit)")
class AuditPurchaseNoteUseCaseTest {

    private static final int EXERCISE = 2026;

    private static final int NOTE_NUMBER = 100;

    private static final String DOCUMENT_KEY = "26/000100";

    private static final LocalDate ISSUE_DATE = LocalDate.of(2026, 3, 1);

    private final ErpPurchaseNoteAuditGateway gateway = mock(ErpPurchaseNoteAuditGateway.class);

    private final ErpPurchasePaymentMethodReferenceGateway paymentMethodReference =
            mock(ErpPurchasePaymentMethodReferenceGateway.class);

    private final PurchaseNoteAuditor auditor = new PurchaseNoteAuditor(gateway, paymentMethodReference);

    private final AuditPurchaseNoteUseCase useCase = new AuditPurchaseNoteUseCase(auditor);

    @BeforeEach
    void answerTheExpectedSnapshotByDefault() {
        when(gateway.expectedSnapshot(any(), any()))
                .thenReturn(snapshot(DOCUMENT_KEY, headerColumns(), List.of(line(1, lineColumns()))));
    }

    @Test
    @DisplayName("reports no discrepancies when the note is identical in the external ERP")
    void execute_reports_no_discrepancies_when_the_note_is_identical_in_the_external_erp() {
        when(gateway.findSnapshot(any(), any()))
                .thenReturn(Optional.of(snapshot(DOCUMENT_KEY, headerColumns(), List.of(line(1, lineColumns())))));

        AuditResultDto report = useCase.execute(aCommand());

        assertThat(report.documentKey()).isEqualTo(DOCUMENT_KEY);
        assertThat(report.discrepancies()).isEmpty();
    }

    @Test
    @DisplayName("reports a note absent from the external ERP as NOTE_MISSING_IN_ERP")
    void execute_reports_a_note_absent_from_the_external_erp() {
        when(gateway.findSnapshot(any(), any())).thenReturn(Optional.empty());

        AuditResultDto report = useCase.execute(aCommand());

        assertThat(report.documentKey()).isEqualTo(DOCUMENT_KEY);
        assertThat(report.discrepancies())
                .extracting(
                        AuditDiscrepancyDto::scope,
                        AuditDiscrepancyDto::lineNumber,
                        AuditDiscrepancyDto::code,
                        AuditDiscrepancyDto::field,
                        AuditDiscrepancyDto::expectedValue,
                        AuditDiscrepancyDto::actualValue,
                        AuditDiscrepancyDto::severity)
                .containsExactly(tuple(
                        AuditDiscrepancyScope.HEADER,
                        null,
                        AuditDiscrepancyCode.NOTE_MISSING_IN_ERP,
                        null,
                        null,
                        null,
                        AuditDiscrepancySeverity.ERROR));
    }

    @Test
    @DisplayName("reports a differing header column as HEADER_FIELD_MISMATCH")
    void execute_reports_a_differing_header_column_as_header_field_mismatch() {
        Map<AuditColumnKey, AuditColumn> actualColumns = headerColumns();
        actualColumns.put(AuditColumnKey.TOTAL_AMOUNT, exact("61.500000"));
        when(gateway.findSnapshot(any(), any()))
                .thenReturn(Optional.of(snapshot(DOCUMENT_KEY, actualColumns, List.of(line(1, lineColumns())))));

        AuditResultDto report = useCase.execute(aCommand());

        assertThat(report.discrepancies())
                .extracting(
                        AuditDiscrepancyDto::scope,
                        AuditDiscrepancyDto::code,
                        AuditDiscrepancyDto::field,
                        AuditDiscrepancyDto::expectedValue,
                        AuditDiscrepancyDto::actualValue,
                        AuditDiscrepancyDto::severity)
                .containsExactly(tuple(
                        AuditDiscrepancyScope.HEADER,
                        AuditDiscrepancyCode.HEADER_FIELD_MISMATCH,
                        "TOTAL_AMOUNT",
                        "36.300000",
                        "61.500000",
                        AuditDiscrepancySeverity.ERROR));
    }

    @Test
    @DisplayName("reports a differing line column as LINE_FIELD_MISMATCH")
    void execute_reports_a_differing_line_column_as_line_field_mismatch() {
        Map<AuditColumnKey, AuditColumn> actualLineColumns = lineColumns();
        actualLineColumns.put(AuditColumnKey.UNIT_PRICE, exact("16.000000"));
        when(gateway.findSnapshot(any(), any()))
                .thenReturn(Optional.of(snapshot(DOCUMENT_KEY, headerColumns(),
                        List.of(line(1, actualLineColumns)))));

        AuditResultDto report = useCase.execute(aCommand());

        assertThat(report.discrepancies())
                .extracting(
                        AuditDiscrepancyDto::scope,
                        AuditDiscrepancyDto::lineNumber,
                        AuditDiscrepancyDto::code,
                        AuditDiscrepancyDto::field,
                        AuditDiscrepancyDto::expectedValue,
                        AuditDiscrepancyDto::actualValue)
                .containsExactly(tuple(
                        AuditDiscrepancyScope.LINE,
                        1,
                        AuditDiscrepancyCode.LINE_FIELD_MISMATCH,
                        "lines[1].UNIT_PRICE",
                        "15.000000",
                        "16.000000"));
    }

    @Test
    @DisplayName("reports a line of the payload absent in the external ERP as LINE_MISSING_IN_ERP")
    void execute_reports_a_line_absent_in_the_external_erp_as_line_missing_in_erp() {
        when(gateway.findSnapshot(any(), any()))
                .thenReturn(Optional.of(snapshot(DOCUMENT_KEY, headerColumns(), List.of())));

        AuditResultDto report = useCase.execute(aCommand());

        assertThat(report.discrepancies())
                .extracting(
                        AuditDiscrepancyDto::scope,
                        AuditDiscrepancyDto::lineNumber,
                        AuditDiscrepancyDto::code,
                        AuditDiscrepancyDto::field,
                        AuditDiscrepancyDto::severity)
                .containsExactly(tuple(
                        AuditDiscrepancyScope.LINE,
                        1,
                        AuditDiscrepancyCode.LINE_MISSING_IN_ERP,
                        null,
                        AuditDiscrepancySeverity.ERROR));
    }

    @Test
    @DisplayName("reports a line of the external ERP absent in the payload as LINE_UNEXPECTED_IN_ERP")
    void execute_reports_an_unexpected_line_of_the_external_erp_as_line_unexpected_in_erp() {
        when(gateway.expectedSnapshot(any(), any()))
                .thenReturn(snapshot(DOCUMENT_KEY, headerColumns(), List.of()));
        when(gateway.findSnapshot(any(), any()))
                .thenReturn(Optional.of(snapshot(DOCUMENT_KEY, headerColumns(),
                        List.of(line(7, lineColumns())))));

        AuditResultDto report = useCase.execute(aCommand());

        assertThat(report.discrepancies())
                .extracting(
                        AuditDiscrepancyDto::scope,
                        AuditDiscrepancyDto::lineNumber,
                        AuditDiscrepancyDto::code,
                        AuditDiscrepancyDto::severity)
                .containsExactly(tuple(
                        AuditDiscrepancyScope.LINE,
                        7,
                        AuditDiscrepancyCode.LINE_UNEXPECTED_IN_ERP,
                        AuditDiscrepancySeverity.WARNING));
    }

    @Test
    @DisplayName("asks the external ERP for the note by its natural key")
    void execute_asks_the_external_erp_for_the_note_by_its_natural_key() {
        when(gateway.findSnapshot(any(), any()))
                .thenReturn(Optional.of(snapshot(DOCUMENT_KEY, headerColumns(), List.of(line(1, lineColumns())))));

        useCase.execute(aCommand());

        verify(gateway).findSnapshot(Exercise.create(EXERCISE), NoteNumber.create(NOTE_NUMBER));
    }

    @Test
    @DisplayName("asks for the expected snapshot before the actual one and takes the report key from it")
    void execute_asks_for_the_expected_snapshot_before_the_actual_one() {
        when(gateway.findSnapshot(any(), any()))
                .thenReturn(Optional.of(snapshot("99/999999", headerColumns(), List.of(line(1, lineColumns())))));

        AuditResultDto report = useCase.execute(aCommand());

        InOrder order = inOrder(gateway);
        order.verify(gateway).expectedSnapshot(any(), any());
        order.verify(gateway).findSnapshot(any(), any());
        assertThat(report.documentKey()).isEqualTo(DOCUMENT_KEY);
    }

    @Test
    @DisplayName("audits a taxable base that does not match the sum of its lines instead of rejecting it")
    void execute_audits_an_inconsistent_taxable_base_instead_of_rejecting_it() {
        when(gateway.findSnapshot(any(), any()))
                .thenReturn(Optional.of(snapshot(DOCUMENT_KEY, headerColumns(), List.of(line(1, lineColumns())))));
        PurchaseNoteCommand command = new PurchaseNoteCommand(
                EXERCISE,
                "MAIN",
                NOTE_NUMBER,
                new PurchaseNoteCommand.Dates(ISSUE_DATE, null, ISSUE_DATE),
                new PurchaseNoteCommand.References(null, null, null),
                new PurchaseNoteCommand.Provider(42, "Proveedor Uno"),
                null,
                new PurchaseNoteCommand.PaymentMethod("C1", null, null, null),
                null,
                new PurchaseNoteCommand.TaxConfiguration("R1", "NONE",
                        List.of(new PurchaseNoteCommand.VatRate("STANDARD", new BigDecimal("21.00"))), null),
                new PurchaseNoteCommand.Totals(new BigDecimal("99.00"), new BigDecimal("6.30"),
                        new BigDecimal("0.00"), new BigDecimal("105.30"),
                        List.of(new PurchaseNoteCommand.BreakdownLine("STANDARD", new BigDecimal("21.00"),
                                new BigDecimal("99.00"), new BigDecimal("6.30"), new BigDecimal("105.30")))),
                null,
                new PurchaseNoteCommand.Observations(null, null),
                new PurchaseNoteCommand.Currency("EUR", null),
                List.of(new PurchaseNoteCommand.Line(1, "ART-1", "raw material", new BigDecimal("1.500"),
                        new BigDecimal("2.000"), -1,
                        new PurchaseNoteCommand.Pricing(new BigDecimal("10.00"), new BigDecimal("15.00"),
                                new PurchaseNoteCommand.Discount("NONE", null, null)),
                        new PurchaseNoteCommand.TaxInfo("STANDARD", new BigDecimal("21.00")),
                        List.of(), List.of())));

        AuditResultDto report = useCase.execute(command);

        assertThat(report.documentKey()).isEqualTo(DOCUMENT_KEY);
    }

    @Test
    @DisplayName("rejects a malformed payload and never consults the external ERP")
    void execute_rejects_a_malformed_payload_and_never_consults_the_external_erp() {
        PurchaseNoteCommand command = new PurchaseNoteCommand(
                EXERCISE,
                "MAIN",
                NOTE_NUMBER,
                new PurchaseNoteCommand.Dates(ISSUE_DATE, null, ISSUE_DATE),
                new PurchaseNoteCommand.References(null, null, null),
                new PurchaseNoteCommand.Provider(42, "Proveedor Uno"),
                null,
                new PurchaseNoteCommand.PaymentMethod("C1", null, null, null),
                null,
                new PurchaseNoteCommand.TaxConfiguration("R1", "NONE",
                        List.of(new PurchaseNoteCommand.VatRate("STANDARD", new BigDecimal("21.00"))), null),
                new PurchaseNoteCommand.Totals(null, new BigDecimal("6.30"),
                        new BigDecimal("0.00"), new BigDecimal("36.30"),
                        List.of(new PurchaseNoteCommand.BreakdownLine("STANDARD", new BigDecimal("21.00"),
                                new BigDecimal("30.00"), new BigDecimal("6.30"), new BigDecimal("36.30")))),
                null,
                new PurchaseNoteCommand.Observations(null, null),
                new PurchaseNoteCommand.Currency("EUR", null),
                List.of(new PurchaseNoteCommand.Line(1, "ART-1", "raw material", new BigDecimal("1.500"),
                        new BigDecimal("2.000"), -1,
                        new PurchaseNoteCommand.Pricing(new BigDecimal("10.00"), new BigDecimal("15.00"),
                                new PurchaseNoteCommand.Discount("NONE", null, null)),
                        new PurchaseNoteCommand.TaxInfo("STANDARD", new BigDecimal("21.00")),
                        List.of(), List.of())));

        assertThatThrownBy(() -> useCase.execute(command))
                .isInstanceOf(InvalidAmountException.class);

        verify(gateway, never()).expectedSnapshot(any(), any());
        verify(gateway, never()).findSnapshot(any(), any());
    }

    private static PurchaseNoteCommand aCommand() {
        return PurchaseNoteCommandFixtures.aCommand(EXERCISE, NOTE_NUMBER);
    }

    private static Map<AuditColumnKey, AuditColumn> headerColumns() {
        Map<AuditColumnKey, AuditColumn> columns = new LinkedHashMap<>();
        columns.put(AuditColumnKey.PROVIDER_CODE, exact("42"));
        columns.put(AuditColumnKey.PAYMENT_METHOD, exact("C1"));
        columns.put(AuditColumnKey.ISSUE_DATE, exact("2026-03-01"));
        columns.put(AuditColumnKey.TAX_BASE_1, exact("30.000000"));
        columns.put(AuditColumnKey.TAX_AMOUNT_1, exact("6.300000"));
        columns.put(AuditColumnKey.TOTAL_AMOUNT, exact("36.300000"));
        return columns;
    }

    private static Map<AuditColumnKey, AuditColumn> lineColumns() {
        Map<AuditColumnKey, AuditColumn> columns = new LinkedHashMap<>();
        columns.put(AuditColumnKey.LINE_NUMBER, exact("1"));
        columns.put(AuditColumnKey.ARTICLE_CODE, exact("ART-1"));
        columns.put(AuditColumnKey.LINE_DESCRIPTION, new AuditColumn("raw material", AuditColumnKind.TRUNCATABLE));
        columns.put(AuditColumnKey.ORDERED_QUANTITY, exact("2.000000"));
        columns.put(AuditColumnKey.SHIPPED_QUANTITY, exact("2.000000"));
        columns.put(AuditColumnKey.UNIT_PRICE, exact("15.000000"));
        columns.put(AuditColumnKey.UNIT_COST, exact("15.000000"));
        columns.put(AuditColumnKey.LINE_SUBTOTAL, exact("30.000000"));
        return columns;
    }

    private static AuditLineSnapshot line(int lineNumber, Map<AuditColumnKey, AuditColumn> columns) {
        return new AuditLineSnapshot(lineNumber, columns);
    }

    private static AuditColumn exact(String value) {
        return new AuditColumn(value, AuditColumnKind.EXACT);
    }

    private static AuditSnapshot snapshot(
            String documentKey, Map<AuditColumnKey, AuditColumn> columns, List<AuditLineSnapshot> lines) {
        return new AuditSnapshot(documentKey, columns, lines);
    }
}
