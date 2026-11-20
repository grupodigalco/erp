package com.digalco.erp.sales.note.infrastructure.erp.wingest.gateway;

import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.entities.SalesNoteLine;
import com.digalco.erp.shared.domain.valueobjects.fiscal.NoteNumber;
import com.digalco.erp.sales.note.domain.valueobjects.SalesNoteId;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteEntityMapper;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteLineEntityMapper;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.repository.WingestSalesNoteJpaRepository;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.repository.WingestSalesNoteLineJpaRepository;
import com.digalco.erp.shared.application.audit.AuditColumnKey;
import com.digalco.erp.shared.application.audit.AuditSnapshot;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.domain.exception.TechnicalFailureException;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.infrastructure.erp.wingest.mapping.WingestDateTranslator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("WingestSalesNoteAuditGateway — the Wingest adapter of the sales note audit port")
class WingestSalesNoteAuditGatewayTest {

    private static final String CHANNEL = "B";

    // Wingest stores the fiscal year in a two digit column, so every access to the ERP uses the
    // two digit form of the domain exercise (ADR-037).
    private static final int STORED_EXERCISE = 26;

    private static final int NOTE_NUMBER = 100;

    private static final String FORPAG_CODE = "G0";

    // The canonical code the catalogue of postal codes holds for the code Datom sent.
    private static final String CANONICAL_POSTAL_CODE = "15010";

    private final WingestSalesNoteJpaRepository headerRepository = mock(WingestSalesNoteJpaRepository.class);

    private final WingestSalesNoteLineJpaRepository lineRepository = mock(WingestSalesNoteLineJpaRepository.class);

    private final WingestSalesNoteAuditGateway gateway = new WingestSalesNoteAuditGateway(headerRepository,
            lineRepository);

    @Test
    @DisplayName("The expected snapshot carries the key of the document and the comparable columns")
    void expected_snapshot_carries_the_key_and_the_comparable_columns() {
        AuditSnapshot snapshot = gateway.expectedSnapshot(SalesNoteMother.aNote(), projection(), null);

        assertThat(snapshot.documentKey()).isEqualTo("26/000100");
        assertThat(snapshot.columns()).hasSize(58);
        assertThat(snapshot.columns().get(AuditColumnKey.CUSTOMER_CODE).value()).isEqualTo("205");
        assertThat(snapshot.lines()).hasSize(2);
        assertThat(snapshot.lines().get(0).columns()).hasSize(17);
    }

    @Test
    @DisplayName("The expected snapshot of a note without a payment method carries an empty code")
    void expected_snapshot_without_a_payment_method_carries_an_empty_code() {
        AuditSnapshot snapshot = gateway.expectedSnapshot(SalesNoteMother.aNote(), null, null);

        assertThat(snapshot.columns()).hasSize(58);
        assertThat(snapshot.documentKey()).isEqualTo("26/000100");
    }

    @Test
    @DisplayName("The expected snapshot carries the canonical postal code of the catalogue, not the one of the payload")
    void expected_snapshot_carries_the_canonical_postal_code_of_the_catalogue_not_the_one_of_the_payload() {
        AuditSnapshot snapshot = gateway.expectedSnapshot(SalesNoteMother.aNote(), projection(),
                new PostalCodeProjection(CANONICAL_POSTAL_CODE, "A Coruña", "A Coruña", "España", "ES"));

        assertThat(snapshot.columns()).containsKey(AuditColumnKey.DELIVERY_POSTAL_CODE);
        assertThat(snapshot.columns().get(AuditColumnKey.DELIVERY_POSTAL_CODE).value())
                .isEqualTo(CANONICAL_POSTAL_CODE);
    }

    @Test
    @DisplayName("The snapshot of a note that is not in the ERP is absent")
    void the_snapshot_of_a_note_that_is_not_in_the_erp_is_absent() {
        when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, NOTE_NUMBER))
                .thenReturn(Optional.empty());

        assertThat(gateway.findSnapshot(SalesNoteId.create(Exercise.create(2026), NoteNumber.create(NOTE_NUMBER)))).isEmpty();
    }

    @Test
    @DisplayName("The note is looked up by its natural key: channel, exercise and number")
    void the_note_is_looked_up_by_its_natural_key() {
        when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, NOTE_NUMBER))
                .thenReturn(Optional.empty());

        gateway.findSnapshot(SalesNoteId.create(Exercise.create(2026), NoteNumber.create(NOTE_NUMBER)));

        verify(headerRepository).findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, NOTE_NUMBER);
    }

    @Test
    @DisplayName("The snapshot of a stored note carries the columns and the lines of the row")
    void the_snapshot_of_a_stored_note_carries_the_columns_and_the_lines() {
        stubStoredNote(SalesNoteMother.aNote());

        Optional<AuditSnapshot> snapshot = gateway.findSnapshot(SalesNoteId.create(Exercise.create(2026), NoteNumber.create(NOTE_NUMBER)));

        assertThat(snapshot).isPresent();
        assertThat(snapshot.get().documentKey()).isEqualTo("26/000100");
        assertThat(snapshot.get().columns()).hasSize(58);
        assertThat(snapshot.get().lines()).hasSize(2);
        assertThat(snapshot.get().lines().get(0).lineNumber()).isEqualTo(1);
    }

    @Test
    @DisplayName("The range of the audit is queried as a window inclusive by day")
    void the_range_of_the_audit_is_queried_as_a_window_inclusive_by_day() {
        LocalDate from = LocalDate.of(2026, 3, 1);
        LocalDate to = LocalDate.of(2026, 3, 31);
        when(headerRepository.findByIssueDateRange(eq(CHANNEL), any(LocalDateTime.class),
                any(LocalDateTime.class))).thenReturn(List.of());

        gateway.findSnapshotsBetween(from, to);

        verify(headerRepository).findByIssueDateRange(CHANNEL, WingestDateTranslator.toColumn(from),
                WingestDateTranslator.exclusiveUpperBound(to));
    }

    @Test
    @DisplayName("A range that ends on the last representable day does not fail")
    void the_range_of_the_audit_accepts_the_last_representable_day() {
        when(headerRepository.findByIssueDateRange(eq(CHANNEL), any(LocalDateTime.class),
                any(LocalDateTime.class))).thenReturn(List.of());

        assertThatCode(() -> gateway.findSnapshotsBetween(LocalDate.of(2026, 3, 1), LocalDate.MAX))
                .doesNotThrowAnyException();

        verify(headerRepository).findByIssueDateRange(CHANNEL, LocalDate.of(2026, 3, 1).atStartOfDay(),
                LocalDateTime.MAX);
    }

    @Test
    @DisplayName("Every note of the range is mapped with its lines")
    void every_note_of_the_range_is_mapped_with_its_lines() {
        SalesNote note = SalesNoteMother.aNote();
        SalesNoteEntity entity = SalesNoteEntityMapper.toEntity(note, FORPAG_CODE, 0L);
        when(headerRepository.findByIssueDateRange(eq(CHANNEL), any(LocalDateTime.class),
                any(LocalDateTime.class))).thenReturn(List.of(entity));
        when(lineRepository
                .findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                        CHANNEL, STORED_EXERCISE, NOTE_NUMBER)).thenReturn(List.of(aStoredLine(note, 1),
                aStoredLine(note, 2)));

        List<AuditSnapshot> snapshots = gateway.findSnapshotsBetween(LocalDate.of(2026, 3, 1),
                LocalDate.of(2026, 3, 31));

        assertThat(snapshots).hasSize(1);
        assertThat(snapshots.get(0).documentKey()).isEqualTo("26/000100");
        assertThat(snapshots.get(0).columns()).hasSize(58);
        assertThat(snapshots.get(0).lines()).hasSize(2);
    }

    @Test
    @DisplayName("The expected side and the actual side of the same note produce the same snapshot")
    void the_expected_side_and_the_actual_side_produce_the_same_snapshot() {
        SalesNote note = SalesNoteMother.aNote();
        stubStoredNote(note);

        AuditSnapshot expected = gateway.expectedSnapshot(note, projection(), null);
        AuditSnapshot actual = gateway.findSnapshot(SalesNoteId.create(Exercise.create(2026), NoteNumber.create(NOTE_NUMBER))).orElseThrow();

        assertThat(actual).isEqualTo(expected);
    }

    @Test
    @DisplayName("The audit does not write anything in the ERP")
    void the_audit_does_not_write_anything_in_the_erp() {
        stubStoredNote(SalesNoteMother.aNote());

        gateway.expectedSnapshot(SalesNoteMother.aNote(), projection(), null);
        gateway.findSnapshot(SalesNoteId.create(Exercise.create(2026), NoteNumber.create(NOTE_NUMBER)));

        verify(headerRepository, never()).save(any(SalesNoteEntity.class));
        verify(lineRepository, never()).save(any(SalesNoteLineEntity.class));
        verify(lineRepository, never()).saveAll(any());
        verify(lineRepository, never()).deleteAll(any());
    }

    @Test
    @DisplayName("A technical failure of the ERP while the snapshot is read is reported as a technical failure")
    void a_technical_failure_while_the_snapshot_is_read_is_reported_as_a_technical_failure() {
        when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, NOTE_NUMBER))
                .thenThrow(new DataAccessResourceFailureException("db down"));

        assertThatThrownBy(() -> gateway.findSnapshot(
                SalesNoteId.create(Exercise.create(2026), NoteNumber.create(NOTE_NUMBER))))
                .isInstanceOf(TechnicalFailureException.class)
                .hasMessageContaining("connectivity")
                .hasMessageContaining("db down");
    }

    @Test
    @DisplayName("A technical failure of the ERP while the range is read is reported as a technical failure")
    void a_technical_failure_while_the_range_is_read_is_reported_as_a_technical_failure() {
        when(headerRepository.findByIssueDateRange(eq(CHANNEL), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenThrow(new DataAccessResourceFailureException("db down"));

        assertThatThrownBy(() -> gateway.findSnapshotsBetween(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31)))
                .isInstanceOf(TechnicalFailureException.class)
                .hasMessageContaining("connectivity")
                .hasMessageContaining("db down");
    }

    private void stubStoredNote(SalesNote note) {
        when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, NOTE_NUMBER))
                .thenReturn(Optional.of(SalesNoteEntityMapper.toEntity(note, FORPAG_CODE, 0L)));
        when(lineRepository
                .findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                        CHANNEL, STORED_EXERCISE, NOTE_NUMBER))
                .thenReturn(List.of(aStoredLine(note, 1), aStoredLine(note, 2)));
    }

    // A line already stored in Wingest: it carries the row identity and the line identifier.
    private SalesNoteLineEntity aStoredLine(SalesNote note, int lineNumber) {
        SalesNoteLine line = note.lines().get(lineNumber - 1);
        SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(line, note, 0);
        entity.getIdentification().setNumlin(lineNumber);
        return entity;
    }

    // The projection the application layer hands to the adapter: the code of the projection is
    // the payment method code of the row.
    private static PaymentMethodProjection projection() {
        return new PaymentMethodProjection(FORPAG_CODE, SalesNoteMother.PAYMENT_METHOD_NAME, false);
    }
}
