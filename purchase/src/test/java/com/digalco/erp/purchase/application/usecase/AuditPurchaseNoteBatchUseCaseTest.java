package com.digalco.erp.purchase.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.digalco.erp.purchase.application.dto.AuditPurchaseNoteBatchCommand;
import com.digalco.erp.purchase.application.dto.Discrepancy;
import com.digalco.erp.purchase.application.dto.PurchaseNoteBatchAuditReport;
import com.digalco.erp.purchase.application.dto.PurchaseNoteCommand;
import com.digalco.erp.purchase.application.dto.PurchaseNoteHeader;
import com.digalco.erp.purchase.application.dto.PurchaseNoteLineCommand;
import com.digalco.erp.purchase.application.dto.UnexpectedPurchaseNote;
import com.digalco.erp.purchase.application.error.InvalidAuditBatchRangeException;
import com.digalco.erp.purchase.application.ports.ErpPurchaseNoteAuditGateway;
import com.digalco.erp.shared.application.audit.AuditColumn;
import com.digalco.erp.shared.application.audit.AuditColumnKey;
import com.digalco.erp.shared.application.audit.AuditColumnKind;
import com.digalco.erp.shared.application.audit.AuditDiscrepancyCode;
import com.digalco.erp.shared.application.audit.AuditDiscrepancySeverity;
import com.digalco.erp.shared.application.audit.AuditLineSnapshot;
import com.digalco.erp.shared.application.audit.AuditSnapshot;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("AuditPurchaseNoteBatchUseCase (RF-8d batch purchase note consistency audit)")
class AuditPurchaseNoteBatchUseCaseTest {

    private static final int EXERCISE = 2026;

    private static final int NOTE_NUMBER = 100;

    private static final String DOCUMENT_KEY = "26/000100";

    private static final LocalDate START_DATE = LocalDate.of(2026, 3, 1);

    private static final LocalDate END_DATE = LocalDate.of(2026, 3, 31);

    private final ErpPurchaseNoteAuditGateway gateway = mock(ErpPurchaseNoteAuditGateway.class);

    private final PurchaseNoteAuditor auditor = new PurchaseNoteAuditor(gateway);

    private final AuditPurchaseNoteBatchUseCase useCase = new AuditPurchaseNoteBatchUseCase(auditor, gateway);

    @BeforeEach
    void answerTheExpectedSnapshotByDefault() {
        when(gateway.expectedSnapshot(any()))
                .thenReturn(snapshot(DOCUMENT_KEY, headerColumns(), List.of(line(1, lineColumns()))));
        when(gateway.findByDateRange(any(), any())).thenReturn(List.of());
    }

    @Test
    @DisplayName("reports no discrepancies when every note of the batch matches the external ERP")
    void execute_reports_no_discrepancies_when_every_note_matches() {
        when(gateway.findSnapshot(any(), any()))
                .thenReturn(Optional.of(snapshot(DOCUMENT_KEY, headerColumns(), List.of(line(1, lineColumns())))));

        PurchaseNoteBatchAuditReport report = useCase.execute(aCommand(START_DATE, END_DATE, List.of(aNoteCommand())));

        assertThat(report.startDate()).isEqualTo(START_DATE);
        assertThat(report.endDate()).isEqualTo(END_DATE);
        assertThat(report.reports()).hasSize(1);
        assertThat(report.reports().get(0).documentKey()).isEqualTo(DOCUMENT_KEY);
        assertThat(report.reports().get(0).discrepancies()).isEmpty();
        assertThat(report.unexpectedInErp()).isEmpty();
    }

    @Test
    @DisplayName("reports a note absent from the external ERP as NOTE_MISSING_IN_ERP in its own report")
    void execute_reports_a_note_absent_from_the_external_erp_in_its_own_report() {
        when(gateway.findSnapshot(any(), any())).thenReturn(Optional.empty());

        PurchaseNoteBatchAuditReport report = useCase.execute(aCommand(START_DATE, END_DATE, List.of(aNoteCommand())));

        assertThat(report.reports()).hasSize(1);
        assertThat(report.reports().get(0).discrepancies())
                .extracting(Discrepancy::type, Discrepancy::severity)
                .containsExactly(tuple(AuditDiscrepancyCode.NOTE_MISSING_IN_ERP, AuditDiscrepancySeverity.ERROR));
    }

    @Test
    @DisplayName("reports the notes the external ERP holds inside the range and Datom did not send")
    void execute_reports_the_notes_the_external_erp_holds_and_datom_did_not_send() {
        when(gateway.findSnapshot(any(), any()))
                .thenReturn(Optional.of(snapshot(DOCUMENT_KEY, headerColumns(), List.of(line(1, lineColumns())))));
        when(gateway.findByDateRange(START_DATE, END_DATE)).thenReturn(List.of(aHeader("26/000200", 200)));

        PurchaseNoteBatchAuditReport report = useCase.execute(aCommand(START_DATE, END_DATE, List.of(aNoteCommand())));

        assertThat(report.unexpectedInErp())
                .extracting(
                        UnexpectedPurchaseNote::type,
                        UnexpectedPurchaseNote::documentKey,
                        UnexpectedPurchaseNote::can,
                        UnexpectedPurchaseNote::ejealb,
                        UnexpectedPurchaseNote::numalb,
                        UnexpectedPurchaseNote::fecalb,
                        UnexpectedPurchaseNote::codpro,
                        UnexpectedPurchaseNote::totfac)
                .containsExactly(tuple(
                        AuditDiscrepancyCode.NOTE_UNEXPECTED_IN_ERP,
                        "26/000200",
                        "B",
                        26,
                        200,
                        LocalDate.of(2026, 3, 5),
                        42,
                        new BigDecimal("60.50")));
    }

    @Test
    @DisplayName("does not report as unexpected a note that both sides hold")
    void execute_does_not_report_as_unexpected_a_note_that_both_sides_hold() {
        when(gateway.findSnapshot(any(), any()))
                .thenReturn(Optional.of(snapshot(DOCUMENT_KEY, headerColumns(), List.of(line(1, lineColumns())))));
        when(gateway.findByDateRange(START_DATE, END_DATE)).thenReturn(List.of(aHeader(DOCUMENT_KEY, NOTE_NUMBER)));

        PurchaseNoteBatchAuditReport report = useCase.execute(aCommand(START_DATE, END_DATE, List.of(aNoteCommand())));

        assertThat(report.unexpectedInErp()).isEmpty();
    }

    @Test
    @DisplayName("rejects an inverted range and never consults the external ERP")
    void execute_rejects_an_inverted_range_and_never_consults_the_external_erp() {
        assertThatThrownBy(() -> useCase.execute(aCommand(END_DATE, START_DATE, List.of(aNoteCommand()))))
                .isInstanceOf(InvalidAuditBatchRangeException.class)
                .hasMessage("batch audit end date must not be earlier than the start date");

        verify(gateway, never()).expectedSnapshot(any());
        verify(gateway, never()).findSnapshot(any(), any());
        verify(gateway, never()).findByDateRange(any(), any());
    }

    @Test
    @DisplayName("rejects a missing start date and never consults the external ERP")
    void execute_rejects_a_missing_start_date_and_never_consults_the_external_erp() {
        assertThatThrownBy(() -> useCase.execute(aCommand(null, END_DATE, List.of(aNoteCommand()))))
                .isInstanceOf(InvalidAuditBatchRangeException.class)
                .hasMessage("batch audit start date must not be null");

        verify(gateway, never()).findByDateRange(any(), any());
    }

    @Test
    @DisplayName("rejects a missing end date and never consults the external ERP")
    void execute_rejects_a_missing_end_date_and_never_consults_the_external_erp() {
        assertThatThrownBy(() -> useCase.execute(aCommand(START_DATE, null, List.of(aNoteCommand()))))
                .isInstanceOf(InvalidAuditBatchRangeException.class)
                .hasMessage("batch audit end date must not be null");

        verify(gateway, never()).findByDateRange(any(), any());
    }

    private static AuditPurchaseNoteBatchCommand aCommand(LocalDate startDate, LocalDate endDate,
                                                         List<PurchaseNoteCommand> notes) {
        return new AuditPurchaseNoteBatchCommand(startDate, endDate, notes);
    }

    private static PurchaseNoteCommand aNoteCommand() {
        return new PurchaseNoteCommand(
                EXERCISE,
                NOTE_NUMBER,
                START_DATE,
                42,
                "C1",
                new BigDecimal("30.00"),
                new BigDecimal("6.30"),
                new BigDecimal("36.30"),
                List.of(new PurchaseNoteLineCommand(1, "ART-1", new BigDecimal("2.000000"),
                        new BigDecimal("15.00"), new BigDecimal("30.00"), "raw material")));
    }

    private static PurchaseNoteHeader aHeader(String documentKey, int number) {
        return new PurchaseNoteHeader(documentKey, "B", 26, number, LocalDate.of(2026, 3, 5), 42,
                new BigDecimal("60.50"));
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
