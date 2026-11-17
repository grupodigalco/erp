package com.digalco.erp.purchase.note.infrastructure.erp.wingest.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.digalco.erp.purchase.note.domain.model.PurchaseNote;
import com.digalco.erp.shared.domain.valueobjects.fiscal.NoteNumber;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.PurchaseNoteMother;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteEntity;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteLineEntity;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.PurchaseNoteDefaults;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.PurchaseNoteEntityMapper;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.PurchaseNoteLineEntityMapper;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.snapshot.PurchaseNoteAuditSnapshotMapper;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.repository.PurchaseNoteDocumentKeyRow;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.repository.WingestPurchaseNoteJpaRepository;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.repository.WingestPurchaseNoteLineJpaRepository;
import com.digalco.erp.shared.application.audit.AuditColumnKey;
import com.digalco.erp.shared.application.audit.AuditSnapshot;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.domain.exception.TechnicalFailureException;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.infrastructure.erp.wingest.mapping.WingestDateTranslator;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;

@DisplayName("WingestPurchaseNoteAuditGateway — the read only Wingest adapter of the audit port")
class WingestPurchaseNoteAuditGatewayTest {

    private static final String CHANNEL = "B";

    // Wingest stores the fiscal year in a two digit column, so every access to the ERP uses the
    // two digit form of the domain exercise (ADR-037).
    private static final int STORED_EXERCISE = 26;

    private static final int NOTE_NUMBER = 100;

    private final WingestPurchaseNoteJpaRepository headerRepository = mock(WingestPurchaseNoteJpaRepository.class);

    private final WingestPurchaseNoteLineJpaRepository lineRepository = mock(WingestPurchaseNoteLineJpaRepository.class);

    private final WingestPurchaseNoteAuditGateway gateway =
            new WingestPurchaseNoteAuditGateway(headerRepository, lineRepository);

    @Test
    @DisplayName("The lookup uses the stored exercise and the fixed channel")
    void findSnapshot_looks_the_note_up_by_the_stored_exercise_and_the_fixed_channel() {
        when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, NOTE_NUMBER))
                .thenReturn(Optional.of(aStoredNote()));
        when(lineRepository
                .findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                        CHANNEL, STORED_EXERCISE, NOTE_NUMBER))
                .thenReturn(List.of());

        gateway.findSnapshot(Exercise.create(2026), NoteNumber.create(NOTE_NUMBER));

        verify(headerRepository).findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, NOTE_NUMBER);
        verify(lineRepository)
                .findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                        CHANNEL, STORED_EXERCISE, NOTE_NUMBER);
    }

    @Test
    @DisplayName("A note absent from the ERP is an empty result and not an error")
    void findSnapshot_answers_an_empty_result_for_a_note_absent_from_the_erp() {
        when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, NOTE_NUMBER))
                .thenReturn(Optional.empty());

        assertThat(gateway.findSnapshot(Exercise.create(2026), NoteNumber.create(NOTE_NUMBER))).isEmpty();
    }

    @Test
    @DisplayName("The expected snapshot is built with the writers of the ERP")
    void expectedSnapshot_isBuiltWithTheWritersOfThe_erp() {
        PurchaseNote note = PurchaseNoteMother.aNote();

        AuditSnapshot snapshot = gateway.expectedSnapshot(note, aProjection());

        PurchaseNoteEntity expectedEntity = PurchaseNoteEntityMapper.toEntity(note, 0L, PurchaseNoteMother.PAYMENT_METHOD_CODE);
        List<PurchaseNoteLineEntity> expectedLines = note.lines().stream()
                .map(line -> PurchaseNoteLineEntityMapper.toEntity(line, note, 0))
                .toList();
        assertThat(snapshot).isEqualTo(PurchaseNoteAuditSnapshotMapper.toSnapshot(expectedEntity, expectedLines));
    }

    @Test
    @DisplayName("The expected snapshot holds the catalogue CODE of the payment method, never its name")
    void expectedSnapshot_holds_the_catalogue_code_of_the_payment_method() {
        AuditSnapshot snapshot = gateway.expectedSnapshot(PurchaseNoteMother.aNote(), aProjection());

        assertThat(snapshot.columns().get(AuditColumnKey.PAYMENT_METHOD).value())
                .isEqualTo(PurchaseNoteMother.PAYMENT_METHOD_CODE)
                .isNotEqualTo(PurchaseNoteMother.PAYMENT_METHOD_NAME);
    }

    @Test
    @DisplayName("The audit never writes a row and never reserves an identifier")
    void the_audit_never_writes_and_never_reserves_an_identifier() {
        PurchaseNote note = PurchaseNoteMother.aNote();

        gateway.expectedSnapshot(note, aProjection());

        verifyNoInteractions(headerRepository);
        verifyNoInteractions(lineRepository);
    }

    @Test
    @DisplayName("The actual snapshot is built from the stored row and its stored lines")
    void findSnapshot_builds_the_snapshot_from_the_stored_row_and_its_stored_lines() {
        PurchaseNoteEntity stored = aStoredNote();
        PurchaseNoteLineEntity storedLine = PurchaseNoteLineEntityMapper.toEntity(
                PurchaseNoteMother.aNote().lines().get(0), PurchaseNoteMother.aNote(), 0);
        when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, NOTE_NUMBER))
                .thenReturn(Optional.of(stored));
        when(lineRepository
                .findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                        CHANNEL, STORED_EXERCISE, NOTE_NUMBER))
                .thenReturn(List.of(storedLine));

        AuditSnapshot snapshot = gateway.findSnapshot(Exercise.create(2026), NoteNumber.create(NOTE_NUMBER))
                .orElseThrow();

        assertThat(snapshot).isEqualTo(PurchaseNoteAuditSnapshotMapper.toSnapshot(stored, List.of(storedLine)));
    }

    @Test
    @DisplayName("The channel of the lookup is the channel of the integration and not a parameter")
    void the_channel_of_the_lookup_is_the_channel_of_the_integration() {
        assertThat(PurchaseNoteDefaults.CHANNEL).isEqualTo(CHANNEL);
    }

    @Test
    @DisplayName("The range lookup uses the fixed channel and the half open window of the range")
    void findDocumentKeysByDateRange_uses_the_fixed_channel_and_the_half_open_window() {
        when(headerRepository.findByIssueDateRange(CHANNEL, LocalDate.of(2026, 3, 1).atStartOfDay(),
                LocalDate.of(2026, 3, 5).plusDays(1).atStartOfDay()))
                .thenReturn(List.of());

        gateway.findDocumentKeysByDateRange(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 5));

        verify(headerRepository).findByIssueDateRange(CHANNEL, WingestDateTranslator.toColumn(LocalDate.of(2026, 3, 1)),
                WingestDateTranslator.exclusiveUpperBound(LocalDate.of(2026, 3, 5)));
    }

    @Test
    @DisplayName("A range that ends on the last representable day does not fail")
    void findDocumentKeysByDateRange_accepts_the_last_representable_day() {
        when(headerRepository.findByIssueDateRange(eq(CHANNEL), any(LocalDateTime.class),
                any(LocalDateTime.class))).thenReturn(List.of());

        assertThatCode(() -> gateway.findDocumentKeysByDateRange(LocalDate.of(2026, 3, 1), LocalDate.MAX))
                .doesNotThrowAnyException();

        verify(headerRepository).findByIssueDateRange(CHANNEL, LocalDate.of(2026, 3, 1).atStartOfDay(),
                LocalDateTime.MAX);
    }

    @Test
    @DisplayName("The range lookup maps the row into the document key of the note")
    void findDocumentKeysByDateRange_maps_the_row_into_the_document_key() {
        when(headerRepository.findByIssueDateRange(CHANNEL, LocalDate.of(2026, 3, 1).atStartOfDay(),
                LocalDate.of(2026, 3, 5).plusDays(1).atStartOfDay()))
                .thenReturn(List.of(new PurchaseNoteDocumentKeyRow(STORED_EXERCISE, NOTE_NUMBER)));

        List<String> documentKeys = gateway.findDocumentKeysByDateRange(LocalDate.of(2026, 3, 1),
                LocalDate.of(2026, 3, 5));

        assertThat(documentKeys).containsExactly("26/000100");
    }

    @Test
    @DisplayName("The range lookup reads only the header rows")
    void findDocumentKeysByDateRange_reads_only_the_header_rows() {
        when(headerRepository.findByIssueDateRange(CHANNEL, LocalDate.of(2026, 3, 1).atStartOfDay(),
                LocalDate.of(2026, 3, 5).plusDays(1).atStartOfDay()))
                .thenReturn(List.of());

        gateway.findDocumentKeysByDateRange(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 5));

        verifyNoInteractions(lineRepository);
    }

    @Test
    @DisplayName("A technical failure of the ERP while the snapshot is read is reported as a technical failure")
    void findSnapshot_reports_a_technical_failure_of_the_erp() {
        when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, NOTE_NUMBER))
                .thenThrow(new DataAccessResourceFailureException("db down"));

        assertThatThrownBy(() -> gateway.findSnapshot(Exercise.create(2026), NoteNumber.create(NOTE_NUMBER)))
                .isInstanceOf(TechnicalFailureException.class)
                .hasMessageContaining("connectivity")
                .hasMessageContaining("db down");
    }

    @Test
    @DisplayName("A technical failure of the ERP while the range is read is reported as a technical failure")
    void findDocumentKeysByDateRange_reports_a_technical_failure_of_the_erp() {
        when(headerRepository.findByIssueDateRange(CHANNEL, LocalDate.of(2026, 3, 1).atStartOfDay(),
                LocalDate.of(2026, 3, 5).plusDays(1).atStartOfDay()))
                .thenThrow(new DataAccessResourceFailureException("db down"));

        assertThatThrownBy(() -> gateway.findDocumentKeysByDateRange(LocalDate.of(2026, 3, 1),
                LocalDate.of(2026, 3, 5)))
                .isInstanceOf(TechnicalFailureException.class)
                .hasMessageContaining("connectivity")
                .hasMessageContaining("db down");
    }

    // The catalogue row the payload resolves to: the name is long, the code is the two
    // characters the FORPAG column holds.
    private static PaymentMethodProjection aProjection() {
        return new PaymentMethodProjection(PurchaseNoteMother.PAYMENT_METHOD_CODE,
                PurchaseNoteMother.PAYMENT_METHOD_NAME, false);
    }

    private PurchaseNoteEntity aStoredNote() {
        return PurchaseNoteEntityMapper.toEntity(PurchaseNoteMother.aNote(), 0L, PurchaseNoteMother.PAYMENT_METHOD_CODE);
    }
}
