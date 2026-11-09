package com.digalco.erp.sales.note.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.digalco.erp.catalog.infrastructure.erp.wingest.testutil.ProductEntityMother;
import com.digalco.erp.sales.note.application.dto.SalesNoteAuditBatchRequestDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteAuditResultDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteCurrencyDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteCustomerDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteDatesDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteDiscrepancyDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteLineDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteLineHierarchyDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteLinePricingDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteLineTaxInfoDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteObservationsDto;
import com.digalco.erp.sales.note.application.dto.SalesNotePaymentMethodDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteReferencesDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteTaxConfigurationDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteTotalsDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteVatBreakdownLineDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteWarrantyDto;
import com.digalco.erp.sales.note.application.mapper.SalesNoteDtoMapper;
import com.digalco.erp.sales.note.application.ports.ErpSalesNoteAuditGateway;
import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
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
import com.digalco.erp.shared.result.Result;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("AuditSalesNoteBatchUseCase (RF-7d sales note consistency audit, batch)")
class AuditSalesNoteBatchUseCaseTest {

    private static final int CUSTOMER_CODE = 1001;

    private static final LocalDate FROM = LocalDate.of(2026, 1, 1);

    private static final LocalDate TO = LocalDate.of(2026, 1, 31);

    private final ErpSalesNoteAuditGateway gateway = mock(ErpSalesNoteAuditGateway.class);

    private final LocatePaymentMethodUseCase locatePaymentMethodUseCase = mock(LocatePaymentMethodUseCase.class);

    // The notes the external ERP holds, with the issue date that decides whether the range
    // query returns them.
    private final List<ErpNote> erpNotes = new ArrayList<>();

    private final AuditSalesNoteBatchUseCase useCase = new AuditSalesNoteBatchUseCase(
            new SalesNoteAuditor(gateway, new SalesNotePaymentMethodResolver(locatePaymentMethodUseCase)),
            new SalesNoteDtoMapper(),
            gateway);

    @BeforeEach
    void resolveThePaymentMethodAndTheSnapshotsByDefault() {
        when(locatePaymentMethodUseCase.locate(any()))
                .thenReturn(new Result.Ok<>(new PaymentMethodProjection(
                        "30", SalesNoteDtoMother.PAYMENT_METHOD_NAME, false)));
        when(gateway.expectedSnapshot(any(), any()))
                .thenAnswer(invocation -> {
                    SalesNote note = invocation.getArgument(0);
                    return snapshot(key(note.id().number().value()), columns(AuditColumnKey.CUSTOMER_CODE, "00001"),
                            List.of());
                });
        when(gateway.findSnapshot(any())).thenReturn(Optional.empty());
        when(gateway.findSnapshotsBetween(any(), any()))
                .thenAnswer(invocation -> {
                    LocalDate from = invocation.getArgument(0);
                    LocalDate to = invocation.getArgument(1);
                    return erpNotes.stream()
                            .filter(note -> !note.issueDate().isBefore(from) && !note.issueDate().isAfter(to))
                            .map(note -> snapshot(note.documentKey(), columns(AuditColumnKey.CUSTOMER_CODE, "00001"), List.of()))
                            .toList();
                });
    }

    @Test
    @DisplayName("lists one result per note, in the order Datom sent them")
    void execute_lists_one_result_per_note_in_the_order_datom_sent_them() {
        List<SalesNoteAuditResultDto> results = useCase.execute(request(List.of(noteDto(42), noteDto(77)))).results();

        assertThat(results).extracting(SalesNoteAuditResultDto::documentKey)
                .containsExactly(key(42), key(77));
    }

    @Test
    @DisplayName("reports a note absent from the external ERP as NOTE_MISSING_IN_ERP")
    void execute_reports_a_note_absent_from_the_external_erp() {
        List<SalesNoteAuditResultDto> results = useCase.execute(request(List.of(noteDto(42)))).results();

        assertThat(results).hasSize(1);
        assertThat(results.get(0).discrepancies())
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
                        key(42),
                        AuditDiscrepancyCode.NOTE_MISSING_IN_ERP,
                        AuditDiscrepancyScope.HEADER,
                        null,
                        null,
                        null,
                        null,
                        AuditDiscrepancySeverity.ERROR));
    }

    @Test
    @DisplayName("reports a note the external ERP holds inside the range and Datom did not send")
    void execute_reports_a_note_the_external_erp_holds_inside_the_range_and_datom_did_not_send() {
        erpNotes.add(new ErpNote(key(99), LocalDate.of(2026, 1, 20)));

        List<SalesNoteDiscrepancyDto> unexpected = useCase.execute(request(List.of(noteDto(42)))).unexpectedInErp();

        assertThat(unexpected)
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
                        key(99),
                        AuditDiscrepancyCode.NOTE_UNEXPECTED_IN_ERP,
                        AuditDiscrepancyScope.HEADER,
                        null,
                        null,
                        null,
                        null,
                        AuditDiscrepancySeverity.WARNING));
    }

    @Test
    @DisplayName("reports no unexpected note when the external ERP holds a note Datom did send")
    void execute_reports_no_unexpected_note_when_the_external_erp_holds_a_note_datom_did_send() {
        erpNotes.add(new ErpNote(key(42), LocalDate.of(2026, 1, 15)));

        List<SalesNoteDiscrepancyDto> unexpected = useCase.execute(request(List.of(noteDto(42)))).unexpectedInErp();

        assertThat(unexpected).isEmpty();
    }

    @Test
    @DisplayName("reports no unexpected note for a note the external ERP holds outside the range")
    void execute_reports_no_unexpected_note_for_a_note_the_external_erp_holds_outside_the_range() {
        erpNotes.add(new ErpNote(key(99), LocalDate.of(2026, 2, 10)));

        List<SalesNoteDiscrepancyDto> unexpected = useCase.execute(request(List.of(noteDto(42)))).unexpectedInErp();

        assertThat(unexpected).isEmpty();
    }

    @Test
    @DisplayName("asks the external ERP for the notes of the range")
    void execute_asks_the_external_erp_for_the_notes_of_the_range() {
        useCase.execute(request(List.of(noteDto(42))));

        verify(gateway).findSnapshotsBetween(FROM, TO);
    }

    @Test
    @DisplayName("rejects an inverted range and never consults the external ERP")
    void execute_rejects_an_inverted_range_and_never_consults_the_external_erp() {
        SalesNoteAuditBatchRequestDto request = new SalesNoteAuditBatchRequestDto(
                LocalDate.of(2026, 2, 1), LocalDate.of(2026, 1, 1), List.of(noteDto(42)));

        assertThatThrownBy(() -> useCase.execute(request))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("to");

        verify(gateway, never()).expectedSnapshot(any(), any());
        verify(gateway, never()).findSnapshot(any());
        verify(gateway, never()).findSnapshotsBetween(any(), any());
    }

    @Test
    @DisplayName("reports a note of another exercise as unexpected even when the number is the same")
    void execute_reports_a_note_of_another_exercise_as_unexpected_even_when_the_number_is_the_same() {
        erpNotes.add(new ErpNote(key(25, 42), LocalDate.of(2026, 1, 20)));

        List<SalesNoteDiscrepancyDto> unexpected = useCase.execute(request(List.of(noteDto(42)))).unexpectedInErp();

        assertThat(unexpected)
                .extracting(
                        SalesNoteDiscrepancyDto::documentKey,
                        SalesNoteDiscrepancyDto::code)
                .containsExactly(tuple(key(25, 42), AuditDiscrepancyCode.NOTE_UNEXPECTED_IN_ERP));
    }

    @Test
    @DisplayName("reports every note of the range as unexpected when Datom sent none")
    void execute_reports_every_note_of_the_range_as_unexpected_when_datom_sent_none() {
        erpNotes.add(new ErpNote(key(99), LocalDate.of(2026, 1, 20)));

        List<SalesNoteDiscrepancyDto> unexpected = useCase.execute(request(List.of())).unexpectedInErp();

        assertThat(unexpected)
                .extracting(
                        SalesNoteDiscrepancyDto::documentKey,
                        SalesNoteDiscrepancyDto::code)
                .containsExactly(tuple(key(99), AuditDiscrepancyCode.NOTE_UNEXPECTED_IN_ERP));
    }

    private static SalesNoteAuditBatchRequestDto request(List<SalesNoteDto> notes) {
        return new SalesNoteAuditBatchRequestDto(FROM, TO, notes);
    }

    private static String key(int number) {
        return String.format("26/%06d", number);
    }

    private static String key(int exercise, int number) {
        return String.format("%02d/%06d", exercise, number);
    }

    private static SalesNoteDto noteDto(int number) {
        return new SalesNoteDto(
                2026,
                "MAIN",
                number,
                new SalesNoteDatesDto(LocalDate.of(2026, 1, 15), null, LocalDate.of(2026, 1, 10)),
                new SalesNoteReferencesDto(null, null, null),
                new SalesNoteCustomerDto(CUSTOMER_CODE, "Cliente Uno S.L."),
                null,
                new SalesNotePaymentMethodDto(SalesNoteDtoMother.PAYMENT_METHOD_NAME, List.of(10, 20), 30, 2),
                null,
                new SalesNoteTaxConfigurationDto("R1", "NONE", List.of(), null),
                totalsWithOneLine(),
                null,
                new SalesNoteObservationsDto(null, null),
                new SalesNoteCurrencyDto("EUR", new BigDecimal("1.000000")),
                List.of(noteLineDto()));
    }

    // The totals of a note with one line: the line explains the whole taxable base, so the
    // aggregate coherence rules hold for the fixture of this test.
    private static SalesNoteTotalsDto totalsWithOneLine() {
        return new SalesNoteTotalsDto(new BigDecimal("100.00"), new BigDecimal("21.00"),
                new BigDecimal("0.00"), new BigDecimal("121.00"),
                List.of(new SalesNoteVatBreakdownLineDto("STANDARD", new BigDecimal("21.00"),
                        new BigDecimal("100.00"), new BigDecimal("21.00"), new BigDecimal("121.00"))));
    }

    private static SalesNoteLineDto noteLineDto() {
        return new SalesNoteLineDto(
                new SalesNoteLineHierarchyDto(1, "STANDALONE", null, null),
                ProductEntityMother.CANONICAL_SKU,
                "Producto A",
                new BigDecimal("1.000"),
                null,
                new BigDecimal("1"),
                new SalesNoteWarrantyDto("NONE", 0),
                new SalesNoteLinePricingDto(new BigDecimal("60.00"), new BigDecimal("100.00"), null),
                new SalesNoteLineTaxInfoDto("STANDARD", new BigDecimal("21.00")),
                List.of(),
                List.of());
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

    private record ErpNote(String documentKey, LocalDate issueDate) {
    }
}
