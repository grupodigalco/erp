package com.digalco.erp.sales.note.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.digalco.erp.sales.note.application.dto.SalesNoteAuditResultDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteDiscrepancyDto;
import com.digalco.erp.sales.note.application.mapper.SalesNoteDtoMapper;
import com.digalco.erp.sales.note.application.ports.ErpSalesNoteAuditGateway;
import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.valueobjects.NoteNumber;
import com.digalco.erp.shared.application.audit.AuditColumn;
import com.digalco.erp.shared.application.audit.AuditColumnKey;
import com.digalco.erp.shared.application.audit.AuditColumnKind;
import com.digalco.erp.shared.application.audit.AuditDiscrepancyCode;
import com.digalco.erp.shared.application.audit.AuditDiscrepancyScope;
import com.digalco.erp.shared.application.audit.AuditDiscrepancySeverity;
import com.digalco.erp.shared.application.audit.AuditLineSnapshot;
import com.digalco.erp.shared.application.audit.AuditSnapshot;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.result.Result;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

@DisplayName("SalesNoteAuditor (RF-7d sales note consistency audit)")
class SalesNoteAuditorTest {

    private static final int CUSTOMER_CODE = 1001;

    private static final String DOCUMENT_KEY = "2026/000042";

    private static final String PAYMENT_METHOD_NAME = SalesNoteDtoMother.PAYMENT_METHOD_NAME;

    private final ErpSalesNoteAuditGateway gateway = mock(ErpSalesNoteAuditGateway.class);

    private final LocatePaymentMethodUseCase locatePaymentMethodUseCase = mock(LocatePaymentMethodUseCase.class);

    private final SalesNotePaymentMethodResolver paymentMethodResolver =
            new SalesNotePaymentMethodResolver(locatePaymentMethodUseCase);

    private final SalesNoteAuditor auditor = new SalesNoteAuditor(gateway, paymentMethodResolver);

    private final SalesNote note = new SalesNoteDtoMapper().toDomain(SalesNoteDtoMother.aNoteDto(CUSTOMER_CODE));

    @BeforeEach
    void resolveThePaymentMethodAndTheExpectedSnapshotByDefault() {
        when(locatePaymentMethodUseCase.locate(any()))
                .thenReturn(new Result.Ok<>(new PaymentMethodProjection("30", PAYMENT_METHOD_NAME, false)));
        when(gateway.expectedSnapshot(any(), any()))
                .thenReturn(snapshot(DOCUMENT_KEY, columns(AuditColumnKey.CUSTOMER_CODE, "00001"), List.of()));
    }

    @Test
    @DisplayName("produces no discrepancies when the note is in the ERP and both snapshots agree")
    void audit_of_an_identical_note_produces_no_discrepancies() {
        when(gateway.findSnapshot(any(), any()))
                .thenReturn(Optional.of(snapshot(DOCUMENT_KEY, columns(AuditColumnKey.CUSTOMER_CODE, "00001"), List.of())));

        SalesNoteAuditResultDto result = auditor.audit(note);

        assertThat(result.documentKey()).isEqualTo(DOCUMENT_KEY);
        assertThat(result.discrepancies()).isEmpty();
    }

    @Test
    @DisplayName("reports the note missing in the ERP when the external ERP does not hold it")
    void audit_of_a_note_absent_from_the_erp_reports_the_note_missing_in_the_erp() {
        when(gateway.findSnapshot(any(), any())).thenReturn(Optional.empty());

        SalesNoteAuditResultDto result = auditor.audit(note);

        assertThat(result.discrepancies())
                .extracting(
                        SalesNoteDiscrepancyDto::documentKey,
                        SalesNoteDiscrepancyDto::code,
                        SalesNoteDiscrepancyDto::scope,
                        SalesNoteDiscrepancyDto::lineNumber,
                        SalesNoteDiscrepancyDto::field,
                        SalesNoteDiscrepancyDto::expectedValue,
                        SalesNoteDiscrepancyDto::actualValue,
                        SalesNoteDiscrepancyDto::severity)
                .containsExactly(tuple(
                        DOCUMENT_KEY,
                        AuditDiscrepancyCode.NOTE_MISSING_IN_ERP,
                        AuditDiscrepancyScope.HEADER,
                        null,
                        null,
                        null,
                        null,
                        AuditDiscrepancySeverity.ERROR));
    }

    @Test
    @DisplayName("reports the header column that differs from the one the external ERP holds")
    void audit_of_a_note_with_a_different_header_column_reports_a_header_field_mismatch() {
        when(gateway.findSnapshot(any(), any()))
                .thenReturn(Optional.of(snapshot(DOCUMENT_KEY, columns(AuditColumnKey.CUSTOMER_CODE, "00002"), List.of())));

        SalesNoteAuditResultDto result = auditor.audit(note);

        assertThat(result.discrepancies())
                .extracting(
                        SalesNoteDiscrepancyDto::code,
                        SalesNoteDiscrepancyDto::scope,
                        SalesNoteDiscrepancyDto::field,
                        SalesNoteDiscrepancyDto::expectedValue,
                        SalesNoteDiscrepancyDto::actualValue,
                        SalesNoteDiscrepancyDto::severity)
                .containsExactly(tuple(
                        AuditDiscrepancyCode.HEADER_FIELD_MISMATCH,
                        AuditDiscrepancyScope.HEADER,
                        "CUSTOMER_CODE",
                        "00001",
                        "00002",
                        AuditDiscrepancySeverity.ERROR));
    }

    @Test
    @DisplayName("reports the line column that differs from the one the external ERP holds")
    void audit_of_a_note_with_a_different_line_reports_a_line_field_mismatch() {
        when(gateway.expectedSnapshot(any(), any()))
                .thenReturn(snapshot(DOCUMENT_KEY, Map.of(), List.of(line(3, AuditColumnKey.ORDERED_QUANTITY, "01"))));
        when(gateway.findSnapshot(any(), any()))
                .thenReturn(Optional.of(snapshot(DOCUMENT_KEY, Map.of(), List.of(line(3, AuditColumnKey.ORDERED_QUANTITY, "02")))));

        SalesNoteAuditResultDto result = auditor.audit(note);

        assertThat(result.discrepancies())
                .extracting(
                        SalesNoteDiscrepancyDto::code,
                        SalesNoteDiscrepancyDto::scope,
                        SalesNoteDiscrepancyDto::lineNumber,
                        SalesNoteDiscrepancyDto::field,
                        SalesNoteDiscrepancyDto::expectedValue,
                        SalesNoteDiscrepancyDto::actualValue)
                .containsExactly(tuple(
                        AuditDiscrepancyCode.LINE_FIELD_MISMATCH,
                        AuditDiscrepancyScope.LINE,
                        3,
                        "lines[3].ORDERED_QUANTITY",
                        "01",
                        "02"));
    }

    @Test
    @DisplayName("hands the resolved payment method projection to the gateway")
    void audit_hands_the_resolved_payment_method_projection_to_the_gateway() {
        when(gateway.findSnapshot(any(), any()))
                .thenReturn(Optional.of(snapshot(DOCUMENT_KEY, columns(AuditColumnKey.CUSTOMER_CODE, "00001"), List.of())));

        auditor.audit(note);

        ArgumentCaptor<PaymentMethodProjection> projection =
                ArgumentCaptor.forClass(PaymentMethodProjection.class);
        verify(gateway).expectedSnapshot(any(), projection.capture());
        assertThat(projection.getValue().paymentMethodCode()).isEqualTo("30");
    }

    @Test
    @DisplayName("looks the note up by its natural key: exercise and number")
    void audit_looks_the_note_up_by_its_natural_key() {
        when(gateway.findSnapshot(any(), any()))
                .thenReturn(Optional.of(snapshot(DOCUMENT_KEY, columns(AuditColumnKey.CUSTOMER_CODE, "00001"), List.of())));

        auditor.audit(note);

        verify(gateway).findSnapshot(Exercise.create(2026), NoteNumber.create(42));
    }

    private static Map<AuditColumnKey, AuditColumn> columns(AuditColumnKey key, String value) {
        Map<AuditColumnKey, AuditColumn> columns = new LinkedHashMap<>();
        columns.put(key, new AuditColumn(value, AuditColumnKind.EXACT));
        return columns;
    }

    private static AuditLineSnapshot line(int lineNumber, AuditColumnKey key, String value) {
        return new AuditLineSnapshot(lineNumber, columns(key, value));
    }

    private static AuditSnapshot snapshot(
            String documentKey, Map<AuditColumnKey, AuditColumn> columns, List<AuditLineSnapshot> lines) {
        return new AuditSnapshot(documentKey, columns, lines);
    }
}
