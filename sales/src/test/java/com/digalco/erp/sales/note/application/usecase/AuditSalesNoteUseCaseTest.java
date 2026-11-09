package com.digalco.erp.sales.note.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.digalco.erp.sales.note.application.dto.SalesNoteAuditResultDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteDiscrepancyDto;
import com.digalco.erp.sales.note.application.mapper.SalesNoteDtoMapper;
import com.digalco.erp.sales.note.application.ports.ErpSalesNoteAuditGateway;
import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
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

@DisplayName("AuditSalesNoteUseCase (RF-7d sales note consistency audit)")
class AuditSalesNoteUseCaseTest {

    private static final int CUSTOMER_CODE = 1001;

    private static final String DOCUMENT_KEY = "2026/000042";

    private static final String PAYMENT_METHOD_CODE = "30";

    private final ErpSalesNoteAuditGateway gateway = mock(ErpSalesNoteAuditGateway.class);

    private final LocatePaymentMethodUseCase locatePaymentMethodUseCase = mock(LocatePaymentMethodUseCase.class);

    private final SalesNoteAuditor auditor =
            new SalesNoteAuditor(gateway, new SalesNotePaymentMethodResolver(locatePaymentMethodUseCase));

    private final AuditSalesNoteUseCase useCase = new AuditSalesNoteUseCase(auditor, new SalesNoteDtoMapper());

    @BeforeEach
    void resolveThePaymentMethodAndTheExpectedSnapshotByDefault() {
        when(locatePaymentMethodUseCase.locate(any()))
                .thenReturn(new Result.Ok<>(new PaymentMethodProjection(
                        PAYMENT_METHOD_CODE, SalesNoteDtoMother.PAYMENT_METHOD_NAME, false)));
        when(gateway.expectedSnapshot(any(), any()))
                .thenReturn(snapshot(DOCUMENT_KEY, columns(AuditColumnKey.CUSTOMER_CODE, "00001"), List.of()));
    }

    @Test
    @DisplayName("lists the discrepancies of a note")
    void execute_lists_the_discrepancies_of_a_note() {
        when(gateway.findSnapshot(any(), any()))
                .thenReturn(Optional.of(snapshot(DOCUMENT_KEY, columns(AuditColumnKey.CUSTOMER_CODE, "00002"), List.of())));

        SalesNoteAuditResultDto result = useCase.execute(SalesNoteDtoMother.aNoteDto(CUSTOMER_CODE));

        assertThat(result.documentKey()).isEqualTo(DOCUMENT_KEY);
        assertThat(result.discrepancies())
                .extracting(
                        SalesNoteDiscrepancyDto::code,
                        SalesNoteDiscrepancyDto::scope,
                        SalesNoteDiscrepancyDto::lineNumber,
                        SalesNoteDiscrepancyDto::field,
                        SalesNoteDiscrepancyDto::expectedValue,
                        SalesNoteDiscrepancyDto::actualValue,
                        SalesNoteDiscrepancyDto::severity)
                .containsExactly(tuple(
                        AuditDiscrepancyCode.HEADER_FIELD_MISMATCH,
                        AuditDiscrepancyScope.HEADER,
                        null,
                        "CUSTOMER_CODE",
                        "00001",
                        "00002",
                        AuditDiscrepancySeverity.ERROR));
    }

    @Test
    @DisplayName("reports a note absent from the external ERP as NOTE_MISSING_IN_ERP")
    void execute_reports_a_note_absent_from_the_external_erp() {
        when(gateway.findSnapshot(any(), any())).thenReturn(Optional.empty());

        SalesNoteAuditResultDto result = useCase.execute(SalesNoteDtoMother.aNoteDto(CUSTOMER_CODE));

        assertThat(result.documentKey()).isEqualTo(DOCUMENT_KEY);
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
    @DisplayName("reports no discrepancies when the note is identical in the external ERP")
    void execute_reports_no_discrepancies_when_the_note_is_identical_in_the_external_erp() {
        when(gateway.findSnapshot(any(), any()))
                .thenReturn(Optional.of(snapshot(DOCUMENT_KEY, columns(AuditColumnKey.CUSTOMER_CODE, "00001"), List.of())));

        SalesNoteAuditResultDto result = useCase.execute(SalesNoteDtoMother.aNoteDto(CUSTOMER_CODE));

        assertThat(result.documentKey()).isEqualTo(DOCUMENT_KEY);
        assertThat(result.discrepancies()).isEmpty();
    }

    @Test
    @DisplayName("asks the external ERP for the note by its natural key")
    void execute_asks_the_external_erp_for_the_note_by_its_natural_key() {
        when(gateway.findSnapshot(any(), any()))
                .thenReturn(Optional.of(snapshot(DOCUMENT_KEY, columns(AuditColumnKey.CUSTOMER_CODE, "00001"), List.of())));

        useCase.execute(SalesNoteDtoMother.aNoteDto(CUSTOMER_CODE));

        verify(gateway).findSnapshot(Exercise.create(2026), NoteNumber.create(42));
    }

    @Test
    @DisplayName("hands the resolved payment method projection to the external ERP")
    void execute_hands_the_resolved_payment_method_projection_to_the_external_erp() {
        when(gateway.findSnapshot(any(), any()))
                .thenReturn(Optional.of(snapshot(DOCUMENT_KEY, columns(AuditColumnKey.CUSTOMER_CODE, "00001"), List.of())));

        useCase.execute(SalesNoteDtoMother.aNoteDto(CUSTOMER_CODE));

        ArgumentCaptor<PaymentMethodProjection> projection =
                ArgumentCaptor.forClass(PaymentMethodProjection.class);
        verify(gateway).expectedSnapshot(any(), projection.capture());
        assertThat(projection.getValue().paymentMethodCode()).isEqualTo(PAYMENT_METHOD_CODE);
    }

    @Test
    @DisplayName("propagates the domain error of an invalid payload and never consults the external ERP")
    void execute_propagates_the_domain_error_of_an_invalid_payload_and_never_consults_the_external_erp() {
        assertThatThrownBy(() -> useCase.execute(SalesNoteDtoMother.aNoteDtoWithoutCurrency(CUSTOMER_CODE)))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("currency");

        verify(gateway, never()).expectedSnapshot(any(), any());
        verify(gateway, never()).findSnapshot(any(), any());
    }

    private static Map<AuditColumnKey, AuditColumn> columns(AuditColumnKey key, String value) {
        Map<AuditColumnKey, AuditColumn> columns = new LinkedHashMap<>();
        columns.put(key, new AuditColumn(value, AuditColumnKind.EXACT));
        return columns;
    }

    private static AuditSnapshot snapshot(
            String documentKey, Map<AuditColumnKey, AuditColumn> columns, List<AuditLineSnapshot> lines) {
        return new AuditSnapshot(documentKey, columns, lines);
    }
}
