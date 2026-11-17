package com.digalco.erp.purchase.note.infrastructure.erp.wingest.gateway;

import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.PurchaseNotePaymentMethodTooLongException;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.purchase.note.application.usecase.PurchaseNoteAlreadyInvoicedException;
import com.digalco.erp.purchase.note.domain.model.PurchaseNote;
import com.digalco.erp.purchase.note.domain.model.vo.PurchaseNoteId;
import com.digalco.erp.shared.domain.valueobjects.fiscal.NoteNumber;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.PurchaseNoteMother;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteEntity;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteEntityId;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteLineEntity;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.PurchaseNoteDefaults;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.repository.PurchaseNoteBillingStatus;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.repository.WingestPurchaseNoteJpaRepository;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.repository.WingestPurchaseNoteLineJpaRepository;
import com.digalco.erp.shared.domain.exception.TechnicalFailureException;
import com.digalco.erp.shared.domain.valueobjects.billing.BillingSeries;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.infrastructure.erp.wingest.billing.BillingSeriesColumnTranslator;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.key.DomainCounterKey;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.key.TechnicalSequenceKey;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.service.WingestCounterService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.dao.DataAccessResourceFailureException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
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
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("WingestPurchaseNoteGateway — the Wingest adapter of the purchase note port")
class WingestPurchaseNoteGatewayTest {

    private static final String CHANNEL = "B";

    // Wingest stores the fiscal year in a two digit column, so every access to the ERP uses the
    // two digit form of the domain exercise (ADR-037).
    private static final int STORED_EXERCISE = 26;

    // The purchase identifier the counter service hands back on every allocation.
    private static final long ALLOCATED_ID_COMPRA = 777L;

    private final WingestPurchaseNoteJpaRepository headerRepository = mock(WingestPurchaseNoteJpaRepository.class);

    private final WingestPurchaseNoteLineJpaRepository lineRepository = mock(WingestPurchaseNoteLineJpaRepository.class);

    private final WingestCounterService counterService = mock(WingestCounterService.class);

    // The header row the write path persisted: the rehydration reads it back.
    private final AtomicReference<PurchaseNoteEntity> persistedHeader = new AtomicReference<>();

    private final WingestPurchaseNoteGateway gateway = new WingestPurchaseNoteGateway(headerRepository, lineRepository,
            counterService);

    @BeforeEach
    void reserveLineIdentifiersByDefault() {
        // The counter hands back a consecutive block of the size the adapter asks for.
        lenient().when(counterService.nextLineIds(any(TechnicalSequenceKey.class), anyInt(), anyString()))
                .thenAnswer(invocation -> LongStream.rangeClosed(1L, invocation.<Integer>getArgument(1))
                        .boxed().toList());
        // The header the write path persists is the row the rehydration reads back.
        lenient().when(headerRepository.saveAndFlush(any(PurchaseNoteEntity.class)))
                .thenAnswer(invocation -> {
                    PurchaseNoteEntity entity = invocation.getArgument(0);
                    persistedHeader.set(entity);
                    return entity;
                });
    }

    @Test
    @DisplayName("A note whose invoice number is greater than zero is already invoiced")
    void isAlreadyInvoiced_reports_an_invoiced_note() {
        when(headerRepository.findBillingStatusByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100))
                .thenReturn(Optional.of(new PurchaseNoteBillingStatus(987, 2026, new BigDecimal("60.50"))));

        assertThat(gateway.isAlreadyInvoiced(PurchaseNoteId.create(26, 100))).isTrue();
    }

    @Test
    @DisplayName("A note whose invoice number is zero is not invoiced")
    void isAlreadyInvoiced_reports_a_note_that_is_not_invoiced() {
        when(headerRepository.findBillingStatusByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100))
                .thenReturn(Optional.of(new PurchaseNoteBillingStatus(0, 0, new BigDecimal("60.50"))));

        assertThat(gateway.isAlreadyInvoiced(PurchaseNoteId.create(26, 100))).isFalse();
    }

    @Test
    @DisplayName("A note that does not exist is not invoiced")
    void isAlreadyInvoiced_reports_a_note_that_does_not_exist() {
        when(headerRepository.findBillingStatusByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100))
                .thenReturn(Optional.empty());

        assertThat(gateway.isAlreadyInvoiced(PurchaseNoteId.create(26, 100))).isFalse();
    }

    @Test
    @DisplayName("The invoiced state is queried by the natural key: channel, exercise and number")
    void isAlreadyInvoiced_queries_the_natural_key() {
        when(headerRepository.findBillingStatusByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100))
                .thenReturn(Optional.empty());

        gateway.isAlreadyInvoiced(PurchaseNoteId.create(26, 100));

        verify(headerRepository).findBillingStatusByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100);
    }

    @Test
    @DisplayName("The invoiced state is queried with the two digit exercise of a four digit domain exercise")
    void isAlreadyInvoiced_queries_the_two_digit_exercise() {
        when(headerRepository.findBillingStatusByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100))
                .thenReturn(Optional.empty());

        gateway.isAlreadyInvoiced(PurchaseNoteId.create(Exercise.create(2026), NoteNumber.create(100)));

        verify(headerRepository).findBillingStatusByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100);
        verify(headerRepository, never()).findBillingStatusByIdCanAndIdEjealbAndIdNumalb(CHANNEL, 2026, 100);
    }

    @Test
    @DisplayName("The creation returns the note rehydrated from the rows it just persisted")
    void save_of_a_note_that_does_not_exist_returns_the_rehydrated_note() {
        givenTheNoteDoesNotExist();

        PurchaseNote rehydrated = gateway.save(PurchaseNoteMother.aNote(), aProjection());

        assertThat(rehydrated.id()).isEqualTo(PurchaseNoteId.create(26, PurchaseNoteMother.NOTE_NUMBER));
        assertThat(rehydrated.series()).isEqualTo(BillingSeries.MAIN);
        assertThat(rehydrated.provider().code().value()).isEqualTo(PurchaseNoteMother.PROVIDER_CODE);
        assertThat(rehydrated.totals().total().value()).isEqualByComparingTo("60.50");
        assertThat(rehydrated.lines()).hasSize(2);
        assertThat(rehydrated.lines().get(0).sku().value()).isEqualTo("ART-1");
        assertThat(rehydrated.lines().get(1).lineNumber().value()).isEqualTo(2);
    }

    @Test
    @DisplayName("The name of the payment method of the rehydrated note is the description of the catalogue")
    void save_returns_the_note_with_the_name_of_the_catalogue_row() {
        givenTheNoteDoesNotExist();

        PurchaseNote rehydrated = gateway.save(PurchaseNoteMother.aNote(), aProjection());

        assertThat(rehydrated.paymentMethod().paymentMethod().value())
                .isEqualTo(PurchaseNoteMother.PAYMENT_METHOD_NAME);
    }

    @Test
    @DisplayName("The creation stores the header with the provider, the payment method, the totals and the issue date")
    void save_of_a_note_that_does_not_exist_stores_the_header() {
        givenTheNoteDoesNotExist();

        gateway.save(PurchaseNoteMother.aNote(), aProjection());

        PurchaseNoteEntity header = savedHeader();
        assertThat(header.getId().getCan()).isEqualTo(CHANNEL);
        assertThat(header.getId().getEjealb()).isEqualTo(STORED_EXERCISE);
        assertThat(header.getId().getNumalb()).isEqualTo(PurchaseNoteMother.NOTE_NUMBER);
        assertThat(header.getIdentification().getCodpro()).isEqualTo(PurchaseNoteMother.PROVIDER_CODE);
        assertThat(header.getIdentification().getSerfac()).isEqualTo(BillingSeriesColumnTranslator.toColumn(BillingSeries.MAIN));
        assertThat(header.getCommercialConditions().getForpag())
                .as("the column holds the CODE of the catalogue row, never the name")
                .isEqualTo(PurchaseNoteMother.PAYMENT_METHOD_CODE);
        assertThat(header.getTotals().getTotfac()).isEqualByComparingTo("60.50");
        assertThat(header.getTotals().getImpbas1()).isEqualByComparingTo("50.00");
        assertThat(header.getTotals().getImpiva1()).isEqualByComparingTo("10.50");
        assertThat(header.getDates().getFecalb()).isEqualTo(LocalDateTime.of(2026, 3, 1, 0, 0));
        assertThat(header.getDates().getFecped()).isEqualTo(LocalDateTime.of(2026, 3, 1, 0, 0));
    }

    @Test
    @DisplayName("The creation stores every line of the note")
    void save_of_a_note_that_does_not_exist_stores_every_line() {
        givenTheNoteDoesNotExist();

        gateway.save(PurchaseNoteMother.aNote(), aProjection());

        assertThat(savedLines()).hasSize(2);
        assertThat(savedLines().get(0).getIdentification().getNumlin()).isEqualTo(1);
        assertThat(savedLines().get(0).getItem().getCodart()).isEqualTo("ART-1");
        assertThat(savedLines().get(0).getItem().getDesmod()).isEqualTo("raw material");
        assertThat(savedLines().get(0).getPricing().getPre()).isEqualByComparingTo("15.00");
        assertThat(savedLines().get(0).getPricing().getSubtot()).isEqualByComparingTo("30.00");
        assertThat(savedLines().get(1).getIdentification().getNumlin()).isEqualTo(2);
        assertThat(savedLines().get(1).getItem().getDesmod()).isEqualTo("Producto 2");
    }

    @Test
    @DisplayName("The creation allocates the purchase identifier and writes it into the header")
    void save_of_a_note_that_does_not_exist_allocates_the_purchase_identifier() {
        givenTheNoteDoesNotExist();
        when(counterService.nextValue(TechnicalSequenceKey.forPurchaseId(), PurchaseNoteDefaults.USER_CODE))
                .thenReturn(ALLOCATED_ID_COMPRA);

        gateway.save(PurchaseNoteMother.aNote(), aProjection());

        verify(counterService).nextValue(TechnicalSequenceKey.forPurchaseId(), PurchaseNoteDefaults.USER_CODE);
        assertThat(savedHeader().getAudit().getIdcompra()).isEqualTo(ALLOCATED_ID_COMPRA);
    }

    @Test
    @DisplayName("The creation advances the purchase note counter with the stored exercise and the number")
    void save_of_a_note_that_does_not_exist_advances_the_purchase_note_counter() {
        givenTheNoteDoesNotExist();

        gateway.save(PurchaseNoteMother.aNote(), aProjection());

        verify(counterService).ensureAndAdvance(DomainCounterKey.forPurchaseNote(STORED_EXERCISE),
                PurchaseNoteMother.NOTE_NUMBER, PurchaseNoteDefaults.USER_CODE);
    }

    @Test
    @DisplayName("The creation reserves a single block of line identifiers for every line")
    void save_of_a_note_that_does_not_exist_reserves_a_single_block_of_line_identifiers() {
        givenTheNoteDoesNotExist();
        when(counterService.nextLineIds(TechnicalSequenceKey.forLineId(), 2, PurchaseNoteDefaults.USER_CODE))
                .thenReturn(List.of(11L, 12L));

        gateway.save(PurchaseNoteMother.aNote(), aProjection());

        verify(counterService).nextLineIds(TechnicalSequenceKey.forLineId(), 2, PurchaseNoteDefaults.USER_CODE);
        assertThat(savedLines().get(0).getIdentification().getIdlinea()).isEqualTo(11);
        assertThat(savedLines().get(1).getIdentification().getIdlinea()).isEqualTo(12);
    }

    @Test
    @DisplayName("The save of a note whose payment method code exceeds the ERP capacity fails and writes nothing")
    void save_of_a_note_with_an_oversized_payment_method_code_fails_and_writes_nothing() {
        givenTheNoteDoesNotExist();

        assertThatThrownBy(() -> gateway.save(PurchaseNoteMother.aNote(), anOversizedProjection()))
                .isInstanceOf(PurchaseNotePaymentMethodTooLongException.class)
                .hasMessageContaining("2")
                .hasMessageContaining("3")
                .hasMessageNotContaining("ABC");

        verify(headerRepository, never()).save(any(PurchaseNoteEntity.class));
        verify(headerRepository, never()).saveAndFlush(any(PurchaseNoteEntity.class));
        verify(lineRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("The update of an invoiced note fails and writes nothing")
    void save_of_an_invoiced_note_fails_and_writes_nothing() {
        PurchaseNoteEntity stored = aStoredNote();
        stored.getBilling().setNumfac(987);
        givenTheNoteExists(stored);

        assertThatThrownBy(() -> gateway.save(PurchaseNoteMother.aNote(), aProjection()))
                .isInstanceOf(PurchaseNoteAlreadyInvoicedException.class);
        verify(headerRepository, never()).save(any(PurchaseNoteEntity.class));
        verify(lineRepository, never()).deleteAll(any());
        verify(lineRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("The update keeps the purchase identifier and the billing state of the stored row")
    void save_of_an_existing_note_keeps_the_stored_identifiers_and_the_billing_state() {
        PurchaseNoteEntity stored = aStoredNote();
        stored.getAudit().setIdcompra(555L);
        stored.getBilling().setEjefac(2026);
        givenTheNoteExists(stored);
        stubPersistedLines(List.of());

        gateway.save(PurchaseNoteMother.aNote(), aProjection());

        assertThat(stored.getAudit().getIdcompra()).isEqualTo(555L);
        assertThat(stored.getBilling().getEjefac()).isEqualTo(2026);
        assertThat(stored.getBilling().getNumfac()).isZero();
    }

    @Test
    @DisplayName("The update keeps the row identity and the line identifier of a line that survives")
    void save_of_an_existing_note_keeps_the_identity_of_the_line_that_survives() {
        givenTheNoteExists(aStoredNote());
        stubPersistedLines(List.of(aStoredLine(1, 10, 5)));

        gateway.save(PurchaseNoteMother.aNote(), aProjection());

        assertThat(savedLines().get(0).getIdrecno()).isEqualTo(10);
        assertThat(savedLines().get(0).getIdentification().getIdlinea()).isEqualTo(5);
    }

    @Test
    @DisplayName("The update deletes only the lines the note no longer carries")
    void save_of_an_existing_note_deletes_only_the_removed_lines() {
        givenTheNoteExists(aStoredNote());
        stubPersistedLines(List.of(aStoredLine(1, 10, 5), aStoredLine(2, 11, 6)));

        gateway.save(PurchaseNoteMother.aNoteWithASingleLine(), aProjection());

        ArgumentCaptor<Iterable<PurchaseNoteLineEntity>> deleted = ArgumentCaptor.forClass(Iterable.class);
        verify(lineRepository).deleteAll(deleted.capture());
        List<PurchaseNoteLineEntity> removed = new ArrayList<>();
        deleted.getValue().forEach(removed::add);
        assertThat(removed).hasSize(1);
        assertThat(removed.get(0).getIdentification().getNumlin()).isEqualTo(2);
        assertThat(removed.get(0).getIdrecno()).isEqualTo(11);
    }

    @Test
    @DisplayName("The update gives the added lines a new line identifier and reserves a single block for them")
    void save_of_an_existing_note_gives_the_added_lines_a_new_identifier() {
        givenTheNoteExists(aStoredNote());
        stubPersistedLines(List.of(aStoredLine(1, 10, 5)));
        when(counterService.nextLineIds(TechnicalSequenceKey.forLineId(), 1, PurchaseNoteDefaults.USER_CODE))
                .thenReturn(List.of(77L));

        gateway.save(PurchaseNoteMother.aNote(), aProjection());

        verify(counterService).nextLineIds(TechnicalSequenceKey.forLineId(), 1, PurchaseNoteDefaults.USER_CODE);
        assertThat(savedLines().get(0).getIdentification().getIdlinea()).isEqualTo(5);
        assertThat(savedLines().get(1).getIdentification().getIdlinea()).isEqualTo(77);
    }

    @Test
    @DisplayName("The update of a note without added lines reserves no line identifier")
    void save_of_an_existing_note_without_added_lines_reserves_no_line_identifier() {
        givenTheNoteExists(aStoredNote());
        stubPersistedLines(List.of(aStoredLine(1, 10, 5), aStoredLine(2, 11, 6)));

        gateway.save(PurchaseNoteMother.aNote(), aProjection());

        verify(counterService, never()).nextLineIds(any(TechnicalSequenceKey.class), anyInt(), anyString());
        verify(lineRepository, never()).deleteAll(any());
    }

    @Test
    @DisplayName("The update of an existing note consumes neither the purchase identifier nor the note counter")
    void save_of_an_existing_note_does_not_touch_the_counters() {
        givenTheNoteExists(aStoredNote());
        stubPersistedLines(List.of(aStoredLine(1, 10, 5), aStoredLine(2, 11, 6)));

        gateway.save(PurchaseNoteMother.aNote(), aProjection());

        verify(counterService, never()).nextValue(any(TechnicalSequenceKey.class), anyString());
        verify(counterService, never()).ensureAndAdvance(any(DomainCounterKey.class), anyLong(), anyString());
    }

    @Test
    @DisplayName("A note that exists in the ERP exists")
    void exists_reports_a_note_that_exists() {
        givenTheNoteExists(aStoredNote());

        assertThat(gateway.exists(PurchaseNoteId.create(26, 100))).isTrue();
    }

    @Test
    @DisplayName("A note that does not exist in the ERP does not exist")
    void exists_reports_a_note_that_does_not_exist() {
        givenTheNoteDoesNotExist();

        assertThat(gateway.exists(PurchaseNoteId.create(26, 100))).isFalse();
    }

    @Test
    @DisplayName("The existence is queried by the natural key: channel, exercise and number")
    void exists_queries_the_natural_key() {
        givenTheNoteDoesNotExist();

        gateway.exists(PurchaseNoteId.create(26, 100));

        verify(headerRepository).findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100);
    }

    @Test
    @DisplayName("The existence is queried with the two digit exercise of a four digit domain exercise")
    void exists_queries_the_two_digit_exercise() {
        givenTheNoteDoesNotExist();

        gateway.exists(PurchaseNoteId.create(Exercise.create(2026), NoteNumber.create(100)));

        verify(headerRepository).findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100);
        verify(headerRepository, never()).findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, 2026, 100);
    }

    @Test
    @DisplayName("The deletion removes the lines and then the header")
    void delete_removes_the_lines_and_then_the_header() {
        PurchaseNoteEntity stored = aStoredNote();
        List<PurchaseNoteLineEntity> lines = List.of(aStoredLine(1, 10, 5), aStoredLine(2, 11, 6));
        givenTheNoteExists(stored);
        givenTheStoredLines(lines);
        givenTheNoteIsNotInvoiced();

        gateway.delete(PurchaseNoteId.create(26, 100));

        // The order is the contract: the lines go first and reach the database before the header
        // row is removed, because the line table holds a foreign key to the header table.
        ArgumentCaptor<Iterable<PurchaseNoteLineEntity>> deleted = ArgumentCaptor.forClass(Iterable.class);
        InOrder order = inOrder(lineRepository, headerRepository);
        order.verify(lineRepository).deleteAll(deleted.capture());
        order.verify(lineRepository).flush();
        order.verify(headerRepository).delete(stored);
        List<PurchaseNoteLineEntity> removed = new ArrayList<>();
        deleted.getValue().forEach(removed::add);
        assertThat(removed).hasSize(2);
    }

    @Test
    @DisplayName("The deletion of a note that does not exist does nothing")
    void delete_of_a_note_that_does_not_exist_does_nothing() {
        givenTheNoteDoesNotExist();

        gateway.delete(PurchaseNoteId.create(26, 100));

        verify(lineRepository, never()).deleteAll(any());
        verify(headerRepository, never()).delete(any(PurchaseNoteEntity.class));
    }

    @Test
    @DisplayName("The save fails as a technical failure when the reload finds no row")
    void save_with_a_reload_that_finds_no_row_fails_as_a_technical_failure() {
        when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE,
                PurchaseNoteMother.NOTE_NUMBER)).thenReturn(Optional.empty());
        stubPersistedLines(List.of());

        assertThatThrownBy(() -> gateway.save(PurchaseNoteMother.aNote(), aProjection()))
                .isInstanceOf(TechnicalFailureException.class)
                .hasMessageContaining("persistence_failure")
                .hasMessageContaining("missing after save");
    }

    @Test
    @DisplayName("The save fails as a technical failure when the reconciliation does not land the expected lines")
    void save_with_an_incomplete_reconciliation_fails_as_a_technical_failure() {
        givenTheNoteExists(aStoredNote());
        givenTheStoredLines(List.of(aStoredLine(1, 10, 5)));

        assertThatThrownBy(() -> gateway.save(PurchaseNoteMother.aNote(), aProjection()))
                .isInstanceOf(TechnicalFailureException.class)
                .hasMessageContaining("holds the lines");
    }

    @Test
    @DisplayName("The deletion of an invoiced note fails and deletes nothing")
    void delete_of_an_invoiced_note_fails_and_deletes_nothing() {
        PurchaseNoteEntity stored = aStoredNote();
        givenTheNoteExists(stored);
        givenTheStoredLines(List.of(aStoredLine(1, 10, 5)));
        when(headerRepository.findBillingStatusByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100))
                .thenReturn(Optional.of(new PurchaseNoteBillingStatus(987, 2026, new BigDecimal("60.50"))));

        assertThatThrownBy(() -> gateway.delete(PurchaseNoteId.create(26, 100)))
                .isInstanceOf(PurchaseNoteAlreadyInvoicedException.class);

        verify(lineRepository, never()).deleteAll(any());
        verify(headerRepository, never()).delete(any(PurchaseNoteEntity.class));
    }

    @Test
    @DisplayName("The deletion consumes neither the purchase identifier nor the note counter")
    void delete_does_not_touch_the_counters() {
        PurchaseNoteEntity stored = aStoredNote();
        givenTheNoteExists(stored);
        givenTheStoredLines(List.of(aStoredLine(1, 10, 5)));
        givenTheNoteIsNotInvoiced();

        gateway.delete(PurchaseNoteId.create(26, 100));

        verify(counterService, never()).nextValue(any(TechnicalSequenceKey.class), anyString());
        verify(counterService, never()).ensureAndAdvance(any(DomainCounterKey.class), anyLong(), anyString());
        // The block of line identifiers is a counter too: the deletion reserves nothing.
        verify(counterService, never()).nextLineIds(any(TechnicalSequenceKey.class), anyInt(), anyString());
    }

    @Test
    @DisplayName("The save reports a technical failure with the category and the cause of the SQL error")
    void save_reports_a_technical_failure() {
        when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE,
                PurchaseNoteMother.NOTE_NUMBER)).thenThrow(new DataAccessResourceFailureException("db down"));

        assertThatThrownBy(() -> gateway.save(PurchaseNoteMother.aNote(), aProjection()))
                .isInstanceOf(TechnicalFailureException.class)
                .hasMessageContaining("connectivity")
                .hasMessageContaining("db down");
    }

    @Test
    @DisplayName("The deletion reports a technical failure with the category and the cause of the SQL error")
    void delete_reports_a_technical_failure() {
        when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE,
                PurchaseNoteMother.NOTE_NUMBER)).thenThrow(new DataAccessResourceFailureException("db down"));

        assertThatThrownBy(() -> gateway.delete(PurchaseNoteId.create(26, 100)))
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

    // A catalogue that ever returns a code longer than the column is rejected, never truncated.
    private static PaymentMethodProjection anOversizedProjection() {
        return new PaymentMethodProjection("ABC", PurchaseNoteMother.PAYMENT_METHOD_NAME, false);
    }

    private void givenTheNoteDoesNotExist() {
        // The header that the write path persists is the one the rehydration reads back, so the
        // answer of the lookup is empty until the row exists.
        when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE,
                PurchaseNoteMother.NOTE_NUMBER))
                .thenAnswer(invocation -> persistedHeader.get() == null
                        ? Optional.empty()
                        : Optional.of(persistedHeader.get()));
        stubPersistedLines(List.of());
    }

    private void givenTheStoredLines(List<PurchaseNoteLineEntity> stored) {
        when(lineRepository.findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                CHANNEL, STORED_EXERCISE, PurchaseNoteMother.NOTE_NUMBER)).thenReturn(stored);
    }

    private void givenTheNoteIsNotInvoiced() {
        when(headerRepository.findBillingStatusByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, 100))
                .thenReturn(Optional.of(new PurchaseNoteBillingStatus(0, 0, new BigDecimal("60.50"))));
    }

    private void givenTheNoteExists(PurchaseNoteEntity stored) {
        when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE,
                PurchaseNoteMother.NOTE_NUMBER)).thenReturn(Optional.of(stored));
    }

    private PurchaseNoteEntity aStoredNote() {
        PurchaseNoteEntity entity = new PurchaseNoteEntity();
        PurchaseNoteEntityId id = new PurchaseNoteEntityId();
        id.setCan(CHANNEL);
        id.setEjealb(STORED_EXERCISE);
        id.setNumalb(PurchaseNoteMother.NOTE_NUMBER);
        entity.setId(id);
        entity.getIdentification().setCodpro(PurchaseNoteMother.PROVIDER_CODE);
        entity.getIdentification().setSerfac(BillingSeriesColumnTranslator.toColumn(BillingSeries.MAIN));
        entity.getCommercialConditions().setForpag(PurchaseNoteMother.PAYMENT_METHOD_CODE);
        return entity;
    }

    // A line already stored in Wingest: it carries the row identity and the line identifier
    // that the reconciliation has to preserve.
    private PurchaseNoteLineEntity aStoredLine(int lineNumber, int idrecno, int idlinea) {
        PurchaseNoteLineEntity entity = new PurchaseNoteLineEntity();
        entity.setIdrecno(idrecno);
        entity.getIdentification().setCan(CHANNEL);
        entity.getIdentification().setEjealb(STORED_EXERCISE);
        entity.getIdentification().setNumalb(PurchaseNoteMother.NOTE_NUMBER);
        entity.getIdentification().setNumlin(lineNumber);
        entity.getIdentification().setIdlinea(idlinea);
        return entity;
    }

    private void stubPersistedLines(List<PurchaseNoteLineEntity> stored) {
        AtomicReference<List<PurchaseNoteLineEntity>> saved = new AtomicReference<>();
        when(lineRepository.saveAll(any())).thenAnswer(invocation -> {
            Iterable<PurchaseNoteLineEntity> argument = invocation.getArgument(0);
            List<PurchaseNoteLineEntity> entities = new ArrayList<>();
            argument.forEach(entities::add);
            saved.set(entities);
            return entities;
        });
        when(lineRepository.findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                anyString(), anyInt(), anyInt()))
                .thenAnswer(invocation -> saved.get() == null ? stored : saved.get());
    }

    private PurchaseNoteEntity savedHeader() {
        ArgumentCaptor<PurchaseNoteEntity> captor = ArgumentCaptor.forClass(PurchaseNoteEntity.class);
        verify(headerRepository).saveAndFlush(captor.capture());
        return captor.getValue();
    }

    @SuppressWarnings("unchecked")
    private List<PurchaseNoteLineEntity> savedLines() {
        ArgumentCaptor<Iterable<PurchaseNoteLineEntity>> captor = ArgumentCaptor.forClass(Iterable.class);
        verify(lineRepository).saveAll(captor.capture());
        List<PurchaseNoteLineEntity> entities = new ArrayList<>();
        captor.getValue().forEach(entities::add);
        return entities;
    }
}
