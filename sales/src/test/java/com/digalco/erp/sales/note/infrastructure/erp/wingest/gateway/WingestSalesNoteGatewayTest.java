package com.digalco.erp.sales.note.infrastructure.erp.wingest.gateway;

import com.digalco.erp.sales.note.application.usecase.ExternalSalesNoteStatus;
import com.digalco.erp.sales.note.application.usecase.SalesNoteAlreadyInvoicedException;
import com.digalco.erp.sales.note.application.usecase.SalesNoteNotFoundException;
import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.shared.domain.valueobjects.fiscal.NoteNumber;
import com.digalco.erp.sales.note.domain.valueobjects.SalesNoteId;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntityId;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteDefaults;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.repository.SalesNoteBillingStatus;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.repository.WingestSalesNoteJpaRepository;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.repository.WingestSalesNoteLineJpaRepository;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.domain.exception.TechnicalFailureException;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.key.DomainCounterKey;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.key.TechnicalSequenceKey;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.service.WingestCounterService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.dao.DataAccessResourceFailureException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("WingestSalesNoteGateway — the Wingest adapter of the sales note port")
class WingestSalesNoteGatewayTest {

    private static final String CHANNEL = "B";

    // Wingest stores the fiscal year in a two digit column, so every access to the ERP uses the
    // two digit form of the domain exercise (ADR-037).
    private static final int STORED_EXERCISE = 26;

    private static final String FORPAG_CODE = "30";

    // The sale identifier the counter service hands back on every allocation.
    private static final long ALLOCATED_ID_VENTA = 777L;

    private final WingestSalesNoteJpaRepository headerRepository = mock(WingestSalesNoteJpaRepository.class);

    private final WingestSalesNoteLineJpaRepository lineRepository = mock(WingestSalesNoteLineJpaRepository.class);

    private final WingestCounterService counterService = mock(WingestCounterService.class);

    private final WingestSalesNoteGateway gateway = new WingestSalesNoteGateway(headerRepository, lineRepository,
            counterService);

    @BeforeEach
    void reserveLineIdentifiersByDefault() {
        // The counter hands back a consecutive block of the size the adapter asks for.
        lenient().when(counterService.nextLineIds(any(TechnicalSequenceKey.class), anyInt(), anyString()))
                .thenAnswer(invocation -> LongStream.rangeClosed(1L, invocation.<Integer>getArgument(1))
                        .boxed().toList());
    }

    @Test
    @DisplayName("The status of an invoiced note reports the invoice state and the total")
    void findNoteStatus_reports_an_invoiced_note() {
        when(headerRepository.findBillingStatusByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100))
                .thenReturn(Optional.of(new SalesNoteBillingStatus(987, 2026, new BigDecimal("231.00"))));

        Optional<ExternalSalesNoteStatus> status = gateway.findNoteStatus(SalesNoteId.create(Exercise.create(2026), NoteNumber.create(100)));

        assertThat(status).isPresent();
        assertThat(status.get().exists()).isTrue();
        assertThat(status.get().invoiced()).isTrue();
        assertThat(status.get().total()).isEqualByComparingTo(new BigDecimal("231.00"));
    }

    @Test
    @DisplayName("The status of a note without an invoice number reports the note as not invoiced")
    void findNoteStatus_reports_a_note_that_is_not_invoiced() {
        when(headerRepository.findBillingStatusByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100))
                .thenReturn(Optional.of(new SalesNoteBillingStatus(0, 0, new BigDecimal("231.00"))));

        Optional<ExternalSalesNoteStatus> status = gateway.findNoteStatus(SalesNoteId.create(Exercise.create(2026), NoteNumber.create(100)));

        assertThat(status).isPresent();
        assertThat(status.get().exists()).isTrue();
        assertThat(status.get().invoiced()).isFalse();
    }

    @Test
    @DisplayName("The status of an unknown note is absent")
    void findNoteStatus_reports_an_absent_note() {
        when(headerRepository.findBillingStatusByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100))
                .thenReturn(Optional.empty());

        Optional<ExternalSalesNoteStatus> status = gateway.findNoteStatus(SalesNoteId.create(Exercise.create(2026), NoteNumber.create(100)));

        assertThat(status).isEmpty();
    }

    @Test
    @DisplayName("The status is queried by the natural key of the row: channel, exercise and number")
    void findNoteStatus_queries_the_natural_key() {
        when(headerRepository.findBillingStatusByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100))
                .thenReturn(Optional.empty());

        gateway.findNoteStatus(SalesNoteId.create(Exercise.create(2026), NoteNumber.create(100)));

        verify(headerRepository).findBillingStatusByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100);
    }

    @Test
    @DisplayName("The creation persists the header and every line of the note")
    void create_persists_the_header_and_every_line() {
        stubHeaderRoundTrip();
        stubPersistedLines(List.of());

        gateway.create(SalesNoteMother.aNote(), projection(), null);

        ArgumentCaptor<SalesNoteEntity> header = ArgumentCaptor.forClass(SalesNoteEntity.class);
        verify(headerRepository).saveAndFlush(header.capture());
        assertThat(header.getValue().getId().getCan()).isEqualTo(CHANNEL);
        assertThat(header.getValue().getId().getEjealb()).isEqualTo(STORED_EXERCISE);
        assertThat(header.getValue().getId().getNumalb()).isEqualTo(100);
        assertThat(savedLines()).hasSize(2);
    }

    @Test
    @DisplayName("The creation returns the note rehydrated from the persisted rows")
    void create_returns_the_rehydrated_note() {
        stubHeaderRoundTrip();
        stubPersistedLines(List.of());

        SalesNote rehydrated = gateway.create(SalesNoteMother.aNote(), projection(), null);

        assertThat(rehydrated).isNotNull();
        assertThat(rehydrated.id().number().value()).isEqualTo(SalesNoteMother.NOTE_NUMBER);
        assertThat(rehydrated.lines()).hasSize(2);
        assertThat(rehydrated.lines().get(0).sku().value()).isEqualTo("SKU-1");
        assertThat(rehydrated.totals().total().value()).isEqualByComparingTo("231.00");
    }

    @Test
    @DisplayName("The update returns the note rehydrated from the persisted rows")
    void update_returns_the_rehydrated_note() {
        when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100))
                .thenReturn(Optional.of(aStoredNote()));
        stubPersistedLines(List.of());

        SalesNote rehydrated = gateway.update(SalesNoteMother.aNote(), projection(), null);

        assertThat(rehydrated).isNotNull();
        assertThat(rehydrated.lines()).hasSize(2);
    }

    @Test
    @DisplayName("The creation writes the payment method code of the projection into the header")
    void create_writes_the_payment_method_code_of_the_projection() {
        stubHeaderRoundTrip();
        stubPersistedLines(List.of());

        gateway.create(SalesNoteMother.aNote(), projection(), null);

        assertThat(savedHeader().getCommercialConditions().getForpag()).isEqualTo(FORPAG_CODE);
    }

    @Test
    @DisplayName("The creation writes an empty payment method code when the note carries no payment method")
    void create_writes_an_empty_payment_method_code_when_the_note_carries_no_payment_method() {
        stubHeaderRoundTrip();
        stubPersistedLines(List.of());

        gateway.create(SalesNoteMother.aNote(), null, null);

        assertThat(savedHeader().getCommercialConditions().getForpag()).isEmpty();
    }

    @Test
    @DisplayName("The creation reserves a single block of line identifiers for the lines of the note")
    void create_reserves_a_single_block_of_line_identifiers() {
        stubHeaderRoundTrip();
        stubPersistedLines(List.of());
        when(counterService.nextLineIds(TechnicalSequenceKey.forLineId(), 2, SalesNoteDefaults.USER_CODE))
                .thenReturn(List.of(11L, 12L));

        gateway.create(SalesNoteMother.aNote(), projection(), null);

        verify(counterService).nextLineIds(TechnicalSequenceKey.forLineId(), 2, SalesNoteDefaults.USER_CODE);
        assertThat(savedLines().get(0).getIdentification().getIdlinea()).isEqualTo(11);
        assertThat(savedLines().get(1).getIdentification().getIdlinea()).isEqualTo(12);
    }

    @Test
    @DisplayName("The creation requests the sale identifier and writes it into the header")
    void create_requests_the_sale_identifier_and_writes_it_into_the_header() {
        stubHeaderRoundTrip();
        stubPersistedLines(List.of());
        when(counterService.nextValue(TechnicalSequenceKey.forSalesId(), SalesNoteDefaults.USER_CODE))
                .thenReturn(ALLOCATED_ID_VENTA);

        gateway.create(SalesNoteMother.aNote(), projection(), null);

        verify(counterService).nextValue(TechnicalSequenceKey.forSalesId(), SalesNoteDefaults.USER_CODE);
        assertThat(savedHeader().getAudit().getIdventa()).isEqualTo(ALLOCATED_ID_VENTA);
    }

    @Test
    @DisplayName("The creation advances the sales note counter with the exercise and the number of the note")
    void create_advances_the_sales_note_counter_with_the_exercise_and_the_number() {
        stubHeaderRoundTrip();
        stubPersistedLines(List.of());

        gateway.create(SalesNoteMother.aNote(), projection(), null);

        verify(counterService).ensureAndAdvance(DomainCounterKey.forSalesNote(STORED_EXERCISE),
                SalesNoteMother.NOTE_NUMBER, SalesNoteDefaults.USER_CODE);
    }

    @Test
    @DisplayName("The creation fails as a technical failure when the reload finds no row")
    void create_with_a_reload_that_finds_no_row_fails_as_a_technical_failure() {
        when(headerRepository.saveAndFlush(any(SalesNoteEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100))
                .thenReturn(Optional.empty());
        stubPersistedLines(List.of());

        assertThatThrownBy(() -> gateway.create(SalesNoteMother.aNote(), projection(), null))
                .isInstanceOf(TechnicalFailureException.class)
                .hasMessageContaining("persistence_failure")
                .hasMessageContaining("missing after save");
    }

    @Test
    @DisplayName("The update of a note the ERP does not hold fails as a missing note")
    void update_of_a_note_the_erp_does_not_hold_fails_as_not_found() {
        when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> gateway.update(SalesNoteMother.aNote(), projection(), null))
                .isInstanceOf(SalesNoteNotFoundException.class);
    }

    @Test
    @DisplayName("The update fails as a technical failure when the reconciliation does not land the expected lines")
    void update_with_an_incomplete_reconciliation_fails_as_a_technical_failure() {
        when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100))
                .thenReturn(Optional.of(aStoredNote()));
        when(lineRepository.findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                anyString(), anyInt(), anyInt())).thenReturn(List.of(aStoredLine(1, 10, 5)));

        assertThatThrownBy(() -> gateway.update(SalesNoteMother.aNote(), projection(), null))
                .isInstanceOf(TechnicalFailureException.class)
                .hasMessageContaining("holds the lines");
    }

    @Test
    @DisplayName("The update of an invoiced note fails and writes nothing")
    void update_fails_on_an_invoiced_note_and_writes_nothing() {
        SalesNoteEntity stored = aStoredNote();
        stored.getBilling().setNumfac(987);
        when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100)).thenReturn(Optional.of(stored));

        assertThatThrownBy(() -> gateway.update(SalesNoteMother.aNote(), projection(), null))
                .isInstanceOf(SalesNoteAlreadyInvoicedException.class);
        verify(headerRepository, never()).save(any(SalesNoteEntity.class));
        verify(lineRepository, never()).deleteAll(any());
        verify(lineRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("The update reserves a single block of line identifiers for the lines the note adds")
    void update_reserves_a_single_block_for_the_added_lines() {
        when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100))
                .thenReturn(Optional.of(aStoredNote()));
        stubPersistedLines(List.of(aStoredLine(1, 10, 5)));
        when(counterService.nextLineIds(TechnicalSequenceKey.forLineId(), 1, SalesNoteDefaults.USER_CODE))
                .thenReturn(List.of(77L));

        gateway.update(SalesNoteMother.aNote(), projection(), null);

        verify(counterService).nextLineIds(TechnicalSequenceKey.forLineId(), 1, SalesNoteDefaults.USER_CODE);
        assertThat(savedLines().get(1).getIdentification().getIdlinea()).isEqualTo(77);
    }

    @Test
    @DisplayName("The update keeps the row identity and the line identifier of the lines that survive")
    void update_keeps_the_identity_of_the_lines_that_survive() {
        when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100))
                .thenReturn(Optional.of(aStoredNote()));
        stubPersistedLines(List.of(aStoredLine(1, 10, 5)));

        gateway.update(SalesNoteMother.aNote(), projection(), null);

        assertThat(savedLines().get(0).getIdrecno()).isEqualTo(10);
        assertThat(savedLines().get(0).getIdentification().getIdlinea()).isEqualTo(5);
    }

    @Test
    @DisplayName("The update deletes only the lines the note no longer carries")
    void update_deletes_only_the_lines_the_note_no_longer_carries() {
        when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100))
                .thenReturn(Optional.of(aStoredNote()));
        stubPersistedLines(List.of(aStoredLine(1, 10, 5), aStoredLine(2, 11, 6)));

        gateway.update(SalesNoteMother.aNoteWithASingleLine(), projection(), null);

        ArgumentCaptor<Iterable<SalesNoteLineEntity>> deleted = ArgumentCaptor.forClass(Iterable.class);
        verify(lineRepository).deleteAll(deleted.capture());
        List<SalesNoteLineEntity> removed = new ArrayList<>();
        deleted.getValue().forEach(removed::add);
        assertThat(removed).hasSize(1);
        assertThat(removed.get(0).getIdentification().getNumlin()).isEqualTo(2);
        assertThat(removed.get(0).getIdrecno()).isEqualTo(11);
    }

    @Test
    @DisplayName("The update of a note without added lines does not reserve any line identifier")
    void update_without_added_lines_reserves_no_line_identifier() {
        when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100))
                .thenReturn(Optional.of(aStoredNote()));
        stubPersistedLines(List.of(aStoredLine(1, 10, 5), aStoredLine(2, 11, 6)));

        gateway.update(SalesNoteMother.aNote(), projection(), null);

        verify(counterService, never()).nextLineIds(any(TechnicalSequenceKey.class), anyInt(), anyString());
        verify(lineRepository, never()).deleteAll(any());
    }

    @Test
    @DisplayName("The update inserts exactly the lines of the note")
    void update_inserts_exactly_the_lines_of_the_note() {
        when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100))
                .thenReturn(Optional.of(aStoredNote()));
        stubPersistedLines(List.of());
        SalesNote note = SalesNoteMother.aNote();

        gateway.update(note, projection(), null);

        assertThat(savedLines()).hasSize(note.lines().size());
        assertThat(savedLines().get(0).getIdentification().getNumlin()).isEqualTo(1);
        assertThat(savedLines().get(1).getIdentification().getNumlin()).isEqualTo(2);
    }

    @Test
    @DisplayName("The update keeps the stored payment method code when the note carries no payment method")
    void update_keeps_the_stored_payment_method_code_when_the_note_carries_no_payment_method() {
        SalesNoteEntity stored = aStoredNote();
        when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100)).thenReturn(Optional.of(stored));
        stubPersistedLines(List.of());

        gateway.update(SalesNoteMother.aNote(), null, null);

        assertThat(stored.getCommercialConditions().getForpag()).isEqualTo(FORPAG_CODE);
    }

    @Test
    @DisplayName("The update does not request a new sale identifier nor advances the counter")
    void update_does_not_touch_the_counters() {
        when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100))
                .thenReturn(Optional.of(aStoredNote()));
        stubPersistedLines(List.of());

        gateway.update(SalesNoteMother.aNote(), projection(), null);

        verify(counterService, never()).nextValue(any(TechnicalSequenceKey.class), anyString());
        verify(counterService, never()).ensureAndAdvance(any(DomainCounterKey.class), anyLong(), anyString());
    }

    @Test
    @DisplayName("The update keeps the sale identifier of the stored row untouched")
    void update_keeps_the_stored_sale_identifier() {
        SalesNoteEntity stored = aStoredNote();
        stored.getAudit().setIdventa(555L);
        when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100)).thenReturn(Optional.of(stored));
        stubPersistedLines(List.of());

        gateway.update(SalesNoteMother.aNote(), projection(), null);

        assertThat(stored.getAudit().getIdventa()).isEqualTo(555L);
    }

    @Nested
    @DisplayName("the physical exercise of Wingest (two digits)")
    class StoredExercise {

        @Test
        @DisplayName("The status is queried with the two digit exercise of a four digit domain exercise")
        void findNoteStatus_queries_the_two_digit_exercise() {
            when(headerRepository.findBillingStatusByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100))
                    .thenReturn(Optional.empty());

            gateway.findNoteStatus(SalesNoteId.create(Exercise.create(2026), NoteNumber.create(100)));

            verify(headerRepository).findBillingStatusByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100);
            verify(headerRepository, never())
                    .findBillingStatusByIdCanAndIdEjealbAndIdNumalb(CHANNEL, 2026, 100);
        }

        @Test
        @DisplayName("The status of a two digit domain exercise is queried with the same two digits")
        void findNoteStatus_queries_the_two_digit_exercise_of_a_two_digit_domain_exercise() {
            when(headerRepository.findBillingStatusByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100))
                    .thenReturn(Optional.of(new SalesNoteBillingStatus(0, 0, new BigDecimal("231.00"))));

            Optional<ExternalSalesNoteStatus> status = gateway.findNoteStatus(SalesNoteId.create(Exercise.create(26), NoteNumber.create(100)));

            assertThat(status).isPresent();
            verify(headerRepository).findBillingStatusByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100);
        }

        @Test
        @DisplayName("The persisted header carries the two digit exercise")
        void create_persists_the_two_digit_exercise() {
            stubHeaderRoundTrip();
            stubPersistedLines(List.of());

            gateway.create(SalesNoteMother.aNote(), projection(), null);

            assertThat(savedHeader().getId().getEjealb()).isEqualTo(STORED_EXERCISE);
        }

        @Test
        @DisplayName("The persisted lines carry the two digit exercise")
        void create_persists_the_two_digit_exercise_in_the_lines() {
            stubHeaderRoundTrip();
            stubPersistedLines(List.of());

            gateway.create(SalesNoteMother.aNote(), projection(), null);

            assertThat(savedLines().get(0).getIdentification().getEjealb()).isEqualTo(STORED_EXERCISE);
        }

        @Test
        @DisplayName("The counter is advanced with the two digit exercise")
        void create_advances_the_counter_with_the_two_digit_exercise() {
            stubHeaderRoundTrip();
            stubPersistedLines(List.of());

            gateway.create(SalesNoteMother.aNote(), projection(), null);

            verify(counterService).ensureAndAdvance(DomainCounterKey.forSalesNote(STORED_EXERCISE),
                    SalesNoteMother.NOTE_NUMBER, SalesNoteDefaults.USER_CODE);
        }

        @Test
        @DisplayName("The update reconciles the lines of the row under the two digit exercise")
        void update_reconciles_the_lines_under_the_two_digit_exercise() {
            when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100))
                    .thenReturn(Optional.of(aStoredNote()));
            stubPersistedLines(List.of());

            gateway.update(SalesNoteMother.aNote(), projection(), null);

            verify(lineRepository, atLeastOnce())
                    .findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                            CHANNEL, STORED_EXERCISE, 100);
        }

        @Test
        @DisplayName("The deletion reads the lines under the two digit exercise")
        void delete_reads_the_lines_under_the_two_digit_exercise() {
            when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100))
                    .thenReturn(Optional.of(aStoredNote()));

            gateway.delete(SalesNoteId.create(Exercise.create(2026), NoteNumber.create(100)));

            verify(lineRepository)
                    .findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                            CHANNEL, STORED_EXERCISE, 100);
            verify(headerRepository).findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100);
        }
    }

    @Nested
    @DisplayName("delete (the cascade of the note)")
    class Delete {

        @Test
        @DisplayName("The deletion removes the lines of the note and then its header")
        void delete_removes_the_lines_and_then_the_header() {
            when(lineRepository.findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                    CHANNEL, STORED_EXERCISE, 100))
                    .thenReturn(List.of(aStoredLine(1, 10, 5), aStoredLine(2, 11, 6)));
            when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100))
                    .thenReturn(Optional.of(aStoredNote()));

            gateway.delete(SalesNoteId.create(Exercise.create(2026), NoteNumber.create(100)));

            InOrder inOrder = inOrder(lineRepository, headerRepository);
            inOrder.verify(lineRepository).deleteAll(any());
            inOrder.verify(lineRepository).flush();
            inOrder.verify(headerRepository).delete(any(SalesNoteEntity.class));
        }

        @Test
        @DisplayName("The deletion removes exactly the lines of the note")
        void delete_removes_exactly_the_lines_of_the_note() {
            List<SalesNoteLineEntity> stored = List.of(aStoredLine(1, 10, 5), aStoredLine(2, 11, 6));
            when(lineRepository.findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                    CHANNEL, STORED_EXERCISE, 100))
                    .thenReturn(stored);
            when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100))
                    .thenReturn(Optional.of(aStoredNote()));

            gateway.delete(SalesNoteId.create(Exercise.create(2026), NoteNumber.create(100)));

            ArgumentCaptor<Iterable<SalesNoteLineEntity>> deleted = ArgumentCaptor.forClass(Iterable.class);
            verify(lineRepository).deleteAll(deleted.capture());
            List<SalesNoteLineEntity> removed = new ArrayList<>();
            deleted.getValue().forEach(removed::add);
            assertThat(removed).containsExactlyElementsOf(stored);
        }

        @Test
        @DisplayName("The deletion refuses an invoiced note and deletes nothing")
        void delete_refuses_an_invoiced_note_and_deletes_nothing() {
            SalesNoteEntity stored = aStoredNote();
            stored.getBilling().setNumfac(987);
            when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100))
                    .thenReturn(Optional.of(stored));

            assertThatThrownBy(() -> gateway.delete(SalesNoteId.create(Exercise.create(2026), NoteNumber.create(100))))
                    .isInstanceOf(SalesNoteAlreadyInvoicedException.class);

            verify(lineRepository, never()).deleteAll(any());
            verify(headerRepository, never()).delete(any(SalesNoteEntity.class));
        }

        @Test
        @DisplayName("The deletion of a note that does not exist touches nothing")
        void delete_of_a_note_that_does_not_exist_touches_nothing() {
            gateway.delete(SalesNoteId.create(Exercise.create(2026), NoteNumber.create(100)));

            verify(lineRepository, never()).deleteAll(any());
            verify(lineRepository, never()).flush();
            verify(headerRepository, never()).delete(any(SalesNoteEntity.class));
        }

        @Test
        @DisplayName("The deletion looks the note up by its natural key: channel, exercise and number")
        void delete_looks_the_note_up_by_its_natural_key() {
            when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100))
                    .thenReturn(Optional.of(aStoredNote()));

            gateway.delete(SalesNoteId.create(Exercise.create(2026), NoteNumber.create(100)));

            verify(lineRepository)
                    .findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                            CHANNEL, STORED_EXERCISE, 100);
            verify(headerRepository).findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100);
        }
    }

    @Nested
    @DisplayName("a technical failure of the ERP")
    class TechnicalFailure {

        @Test
        @DisplayName("The creation reports a technical failure with the category and the cause of the SQL error")
        void create_reports_a_technical_failure() {
            when(headerRepository.saveAndFlush(any(SalesNoteEntity.class)))
                    .thenThrow(new DataAccessResourceFailureException("db down"));

            assertThatThrownBy(() -> gateway.create(SalesNoteMother.aNote(), projection(), null))
                    .isInstanceOf(TechnicalFailureException.class)
                    .hasMessageContaining("connectivity")
                    .hasMessageContaining("db down");
        }

        @Test
        @DisplayName("The update reports a technical failure with the category and the cause of the SQL error")
        void update_reports_a_technical_failure() {
            when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100))
                    .thenThrow(new DataAccessResourceFailureException("db down"));

            assertThatThrownBy(() -> gateway.update(SalesNoteMother.aNote(), projection(), null))
                    .isInstanceOf(TechnicalFailureException.class)
                    .hasMessageContaining("connectivity")
                    .hasMessageContaining("db down");
        }

        @Test
        @DisplayName("The deletion reports a technical failure with the category and the cause of the SQL error")
        void delete_reports_a_technical_failure() {
            when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100))
                    .thenThrow(new DataAccessResourceFailureException("db down"));

            assertThatThrownBy(() -> gateway.delete(SalesNoteId.create(Exercise.create(2026), NoteNumber.create(100))))
                    .isInstanceOf(TechnicalFailureException.class)
                    .hasMessageContaining("connectivity")
                    .hasMessageContaining("db down");
        }
    }

    // The projection the application layer hands to the adapter: the code of the projection is
    // the payment method code of the row.
    private static PaymentMethodProjection projection() {
        return new PaymentMethodProjection(FORPAG_CODE, SalesNoteMother.PAYMENT_METHOD_NAME, false);
    }

    private SalesNoteEntity aStoredNote() {
        SalesNoteEntity entity = new SalesNoteEntity();
        SalesNoteEntityId id = new SalesNoteEntityId();
        id.setCan(CHANNEL);
        id.setEjealb(STORED_EXERCISE);
        id.setNumalb(100);
        entity.setId(id);
        // The customer code and the series belong to the persisted row, so the rehydration of
        // the header finds them there.
        entity.getIdentification().setCodcli(42);
        entity.getIdentification().setSerfac(1);
        entity.getCommercialConditions().setForpag(FORPAG_CODE);
        return entity;
    }

    // A line already stored in Wingest: it carries the row identity and the line identifier
    // that the reconciliation has to preserve.
    private SalesNoteLineEntity aStoredLine(int lineNumber, int idrecno, int idlinea) {
        SalesNoteLineEntity entity = new SalesNoteLineEntity();
        entity.setIdrecno(idrecno);
        entity.getIdentification().setCan(CHANNEL);
        entity.getIdentification().setEjealb(STORED_EXERCISE);
        entity.getIdentification().setNumalb(100);
        entity.getIdentification().setNumlin(lineNumber);
        entity.getIdentification().setIdlinea(idlinea);
        return entity;
    }

    private void stubHeaderRoundTrip() {
        AtomicReference<SalesNoteEntity> saved = new AtomicReference<>();
        when(headerRepository.saveAndFlush(any(SalesNoteEntity.class))).thenAnswer(invocation -> {
            SalesNoteEntity entity = invocation.getArgument(0);
            saved.set(entity);
            return entity;
        });
        when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100))
                .thenAnswer(invocation -> Optional.ofNullable(saved.get()));
    }

    private void stubPersistedLines(List<SalesNoteLineEntity> stored) {
        AtomicReference<List<SalesNoteLineEntity>> saved = new AtomicReference<>();
        when(lineRepository.saveAll(any())).thenAnswer(invocation -> {
            Iterable<SalesNoteLineEntity> argument = invocation.getArgument(0);
            List<SalesNoteLineEntity> entities = new ArrayList<>();
            argument.forEach(entities::add);
            saved.set(entities);
            return entities;
        });
        when(lineRepository.findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                anyString(), anyInt(), anyInt()))
                .thenAnswer(invocation -> saved.get() == null ? stored : saved.get());
    }

    private SalesNoteEntity savedHeader() {
        ArgumentCaptor<SalesNoteEntity> captor = ArgumentCaptor.forClass(SalesNoteEntity.class);
        verify(headerRepository).saveAndFlush(captor.capture());
        return captor.getValue();
    }

    @SuppressWarnings("unchecked")
    private List<SalesNoteLineEntity> savedLines() {
        ArgumentCaptor<Iterable<SalesNoteLineEntity>> captor = ArgumentCaptor.forClass(Iterable.class);
        verify(lineRepository).saveAll(captor.capture());
        List<SalesNoteLineEntity> entities = new ArrayList<>();
        captor.getValue().forEach(entities::add);
        return entities;
    }
}
