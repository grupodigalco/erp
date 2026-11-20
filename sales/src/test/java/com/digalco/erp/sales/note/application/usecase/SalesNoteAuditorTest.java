package com.digalco.erp.sales.note.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.digalco.erp.shared.application.audit.http.AuditResultDto;
import com.digalco.erp.shared.application.audit.http.AuditDiscrepancyDto;
import com.digalco.erp.sales.note.application.mapper.SalesNoteDtoMapper;
import com.digalco.erp.sales.note.application.ports.ErpSalesNoteAuditGateway;
import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.valueobjects.SalesNoteId;
import com.digalco.erp.shared.application.audit.AuditColumn;
import com.digalco.erp.shared.application.audit.AuditColumnKey;
import com.digalco.erp.shared.application.audit.AuditColumnKind;
import com.digalco.erp.shared.application.audit.AuditDiscrepancyCode;
import com.digalco.erp.shared.application.audit.AuditDiscrepancyScope;
import com.digalco.erp.shared.application.audit.AuditDiscrepancySeverity;
import com.digalco.erp.shared.application.audit.AuditLineSnapshot;
import com.digalco.erp.shared.application.audit.AuditSnapshot;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import com.digalco.erp.shared.application.usecase.PostalCodeError;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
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

    // The canonical code the catalogue holds for the postal code that Datom sent: the expected
    // side of the comparison is the canonical one, never the value that arrived in the payload.
    private static final String CANONICAL_POSTAL_CODE = "15010";

    private final ErpSalesNoteAuditGateway gateway = mock(ErpSalesNoteAuditGateway.class);

    private final LocatePaymentMethodUseCase locatePaymentMethodUseCase = mock(LocatePaymentMethodUseCase.class);

    private final LocatePostalCodeUseCase locatePostalCodeUseCase = mock(LocatePostalCodeUseCase.class);

    private final SalesNotePaymentMethodResolver paymentMethodResolver =
            new SalesNotePaymentMethodResolver(locatePaymentMethodUseCase);

    private final SalesNotePostalCodeResolver postalCodeResolver =
            new SalesNotePostalCodeResolver(locatePostalCodeUseCase);

    private final SalesNoteAuditor auditor =
            new SalesNoteAuditor(gateway, paymentMethodResolver, postalCodeResolver);

    private final SalesNote note = new SalesNoteDtoMapper().toDomain(SalesNoteDtoMother.aNoteDto(CUSTOMER_CODE));

    @BeforeEach
    void resolveThePaymentMethodAndTheExpectedSnapshotByDefault() {
        when(locatePaymentMethodUseCase.locate(any()))
                .thenReturn(new Result.Ok<>(new PaymentMethodProjection("30", PAYMENT_METHOD_NAME, false)));
        when(locatePostalCodeUseCase.locate(any(), any()))
                .thenReturn(new Result.Ok<>(new PostalCodeProjection(CANONICAL_POSTAL_CODE, "A Coruna", "A Coruna",
                        "España", "ES")));
        when(gateway.expectedSnapshot(any(), any(), any()))
                .thenReturn(snapshot(DOCUMENT_KEY, columns(AuditColumnKey.CUSTOMER_CODE, "00001"), List.of()));
    }

    @Test
    @DisplayName("produces no discrepancies when the note is in the ERP and both snapshots agree")
    void audit_of_an_identical_note_produces_no_discrepancies() {
        when(gateway.findSnapshot(any()))
                .thenReturn(Optional.of(snapshot(DOCUMENT_KEY, columns(AuditColumnKey.CUSTOMER_CODE, "00001"), List.of())));

        AuditResultDto result = auditor.audit(note);

        assertThat(result.documentKey()).isEqualTo(DOCUMENT_KEY);
        assertThat(result.discrepancies()).isEmpty();
    }

    @Test
    @DisplayName("reports the note missing in the ERP when the external ERP does not hold it")
    void audit_of_a_note_absent_from_the_erp_reports_the_note_missing_in_the_erp() {
        when(gateway.findSnapshot(any())).thenReturn(Optional.empty());

        AuditResultDto result = auditor.audit(note);

        assertThat(result.discrepancies())
                .extracting(
                        AuditDiscrepancyDto::documentKey,
                        AuditDiscrepancyDto::code,
                        AuditDiscrepancyDto::scope,
                        AuditDiscrepancyDto::lineNumber,
                        AuditDiscrepancyDto::field,
                        AuditDiscrepancyDto::expectedValue,
                        AuditDiscrepancyDto::actualValue,
                        AuditDiscrepancyDto::severity)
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
        when(gateway.findSnapshot(any()))
                .thenReturn(Optional.of(snapshot(DOCUMENT_KEY, columns(AuditColumnKey.CUSTOMER_CODE, "00002"), List.of())));

        AuditResultDto result = auditor.audit(note);

        assertThat(result.discrepancies())
                .extracting(
                        AuditDiscrepancyDto::code,
                        AuditDiscrepancyDto::scope,
                        AuditDiscrepancyDto::field,
                        AuditDiscrepancyDto::expectedValue,
                        AuditDiscrepancyDto::actualValue,
                        AuditDiscrepancyDto::severity)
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
        when(gateway.expectedSnapshot(any(), any(), any()))
                .thenReturn(snapshot(DOCUMENT_KEY, Map.of(), List.of(line(3, AuditColumnKey.ORDERED_QUANTITY, "01"))));
        when(gateway.findSnapshot(any()))
                .thenReturn(Optional.of(snapshot(DOCUMENT_KEY, Map.of(), List.of(line(3, AuditColumnKey.ORDERED_QUANTITY, "02")))));

        AuditResultDto result = auditor.audit(note);

        assertThat(result.discrepancies())
                .extracting(
                        AuditDiscrepancyDto::code,
                        AuditDiscrepancyDto::scope,
                        AuditDiscrepancyDto::lineNumber,
                        AuditDiscrepancyDto::field,
                        AuditDiscrepancyDto::expectedValue,
                        AuditDiscrepancyDto::actualValue)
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
        when(gateway.findSnapshot(any()))
                .thenReturn(Optional.of(snapshot(DOCUMENT_KEY, columns(AuditColumnKey.CUSTOMER_CODE, "00001"), List.of())));

        auditor.audit(note);

        ArgumentCaptor<PaymentMethodProjection> projection =
                ArgumentCaptor.forClass(PaymentMethodProjection.class);
        verify(gateway).expectedSnapshot(any(), projection.capture(), any());
        assertThat(projection.getValue().paymentMethodCode()).isEqualTo("30");
    }

    @Test
    @DisplayName("resolves the delivery postal code of the note against the catalogue")
    void audit_resolves_the_delivery_postal_code_of_the_note_against_the_catalogue() {
        when(gateway.findSnapshot(any()))
                .thenReturn(Optional.of(snapshot(DOCUMENT_KEY, columns(AuditColumnKey.CUSTOMER_CODE, "00001"), List.of())));

        auditor.audit(aNoteWithShippingAddress());

        verify(locatePostalCodeUseCase)
                .locate(any(Country.class), eq(SalesNoteDtoMother.SHIPPING_POSTAL_CODE));
    }

    @Test
    @DisplayName("hands the canonical delivery postal code to the gateway")
    void audit_hands_the_canonical_delivery_postal_code_to_the_gateway() {
        when(gateway.findSnapshot(any()))
                .thenReturn(Optional.of(snapshot(DOCUMENT_KEY, columns(AuditColumnKey.CUSTOMER_CODE, "00001"), List.of())));

        auditor.audit(aNoteWithShippingAddress());

        ArgumentCaptor<PostalCodeProjection> projection = ArgumentCaptor.forClass(PostalCodeProjection.class);
        verify(gateway).expectedSnapshot(any(), any(), projection.capture());
        assertThat(projection.getValue()).isNotNull();
        assertThat(projection.getValue().postalCode()).isEqualTo(CANONICAL_POSTAL_CODE);
    }

    @Test
    @DisplayName("fails with 422 when the catalogue does not resolve the delivery postal code")
    void audit_of_a_note_with_an_unresolvable_delivery_postal_code_fails_with_422() {
        when(locatePostalCodeUseCase.locate(any(), any()))
                .thenReturn(new Result.Error<>(new PostalCodeError.NotFound()));

        assertThatThrownBy(() -> auditor.audit(aNoteWithShippingAddress()))
                .isInstanceOf(SalesNotePostalCodeNotFoundException.class);
    }

    @Test
    @DisplayName("does not consult the postal code catalogue when the note has no delivery address")
    void audit_of_a_note_without_a_delivery_address_does_not_consult_the_postal_code_catalogue() {
        when(gateway.findSnapshot(any()))
                .thenReturn(Optional.of(snapshot(DOCUMENT_KEY, columns(AuditColumnKey.CUSTOMER_CODE, "00001"), List.of())));

        auditor.audit(note);

        verify(locatePostalCodeUseCase, never()).locate(any(), any());
    }

    @Test
    @DisplayName("looks the note up by its natural key: exercise and number")
    void audit_looks_the_note_up_by_its_natural_key() {
        when(gateway.findSnapshot(any()))
                .thenReturn(Optional.of(snapshot(DOCUMENT_KEY, columns(AuditColumnKey.CUSTOMER_CODE, "00001"), List.of())));

        auditor.audit(note);

        verify(gateway).findSnapshot(SalesNoteId.create(2026, 42));
    }

    private SalesNote aNoteWithShippingAddress() {
        return new SalesNoteDtoMapper().toDomain(SalesNoteDtoMother.aNoteDtoWithShippingAddress(CUSTOMER_CODE,
                SalesNoteDtoMother.SHIPPING_POSTAL_CODE));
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
