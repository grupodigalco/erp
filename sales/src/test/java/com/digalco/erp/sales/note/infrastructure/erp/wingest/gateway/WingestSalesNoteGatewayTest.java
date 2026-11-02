package com.digalco.erp.sales.note.infrastructure.erp.wingest.gateway;

import com.digalco.erp.sales.note.application.usecase.ExternalSalesNoteStatus;
import com.digalco.erp.sales.note.application.usecase.SalesNoteAlreadyInvoicedException;
import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.valueobjects.BillingSeries;
import com.digalco.erp.sales.note.domain.valueobjects.NoteNumber;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntityId;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteDefaults;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.repository.SalesNoteBillingStatus;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.repository.WingestSalesNoteJpaRepository;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.repository.WingestSalesNoteLineJpaRepository;
import com.digalco.erp.shared.application.ports.ErpPaymentMethodGateway;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.service.WingestCounterService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("WingestSalesNoteGateway — the Wingest adapter of the sales note port")
class WingestSalesNoteGatewayTest {

    private static final String CHANNEL = "B";

    private static final String FORPAG_CODE = "30";

    // The sale identifier the counter service hands back on every allocation.
    private static final long ALLOCATED_ID_VENTA = 777L;

    private final WingestSalesNoteJpaRepository headerRepository = mock(WingestSalesNoteJpaRepository.class);

    private final WingestSalesNoteLineJpaRepository lineRepository = mock(WingestSalesNoteLineJpaRepository.class);

    private final ErpPaymentMethodGateway paymentMethodGateway = mock(ErpPaymentMethodGateway.class);

    private final WingestCounterService counterService = mock(WingestCounterService.class);

    private final WingestSalesNoteGateway gateway = new WingestSalesNoteGateway(headerRepository, lineRepository,
            paymentMethodGateway, counterService);

    @Test
    @DisplayName("The status of an invoiced note reports the invoice state and the total")
    void findNoteStatus_reports_an_invoiced_note() {
        when(headerRepository.findBillingStatusByIdCanAndIdEjealbAndIdNumalbAndIdentificationSerfac(
                CHANNEL, 2026, 100, BillingSeries.MAIN.code()))
                .thenReturn(Optional.of(new SalesNoteBillingStatus(987, 2026, new BigDecimal("231.00"))));

        Optional<ExternalSalesNoteStatus> status = gateway.findNoteStatus(Exercise.create(2026),
                BillingSeries.MAIN, NoteNumber.create(100));

        assertThat(status).isPresent();
        assertThat(status.get().exists()).isTrue();
        assertThat(status.get().invoiced()).isTrue();
        assertThat(status.get().total()).isEqualByComparingTo(new BigDecimal("231.00"));
    }

    @Test
    @DisplayName("The status of a note without an invoice number reports the note as not invoiced")
    void findNoteStatus_reports_a_note_that_is_not_invoiced() {
        when(headerRepository.findBillingStatusByIdCanAndIdEjealbAndIdNumalbAndIdentificationSerfac(
                CHANNEL, 2026, 100, BillingSeries.MAIN.code()))
                .thenReturn(Optional.of(new SalesNoteBillingStatus(0, 0, new BigDecimal("231.00"))));

        Optional<ExternalSalesNoteStatus> status = gateway.findNoteStatus(Exercise.create(2026),
                BillingSeries.MAIN, NoteNumber.create(100));

        assertThat(status).isPresent();
        assertThat(status.get().exists()).isTrue();
        assertThat(status.get().invoiced()).isFalse();
    }

    @Test
    @DisplayName("The status of an unknown note is absent")
    void findNoteStatus_reports_an_absent_note() {
        when(headerRepository.findBillingStatusByIdCanAndIdEjealbAndIdNumalbAndIdentificationSerfac(
                CHANNEL, 2026, 100, BillingSeries.MAIN.code()))
                .thenReturn(Optional.empty());

        Optional<ExternalSalesNoteStatus> status = gateway.findNoteStatus(Exercise.create(2026),
                BillingSeries.MAIN, NoteNumber.create(100));

        assertThat(status).isEmpty();
    }

    @Test
    @DisplayName("The status is queried by the full natural key: exercise, series and number")
    void findNoteStatus_queries_the_full_natural_key() {
        when(headerRepository.findBillingStatusByIdCanAndIdEjealbAndIdNumalbAndIdentificationSerfac(
                CHANNEL, 2026, 100, BillingSeries.MAIN.code()))
                .thenReturn(Optional.empty());

        gateway.findNoteStatus(Exercise.create(2026), BillingSeries.MAIN, NoteNumber.create(100));

        verify(headerRepository).findBillingStatusByIdCanAndIdEjealbAndIdNumalbAndIdentificationSerfac(
                CHANNEL, 2026, 100, BillingSeries.MAIN.code());
    }

    @Test
    @DisplayName("The creation persists the header and every line of the note")
    void create_persists_the_header_and_every_line() {
        stubHeaderRoundTrip();
        stubPersistedLines();

        gateway.create(SalesNoteMother.aNote());

        ArgumentCaptor<SalesNoteEntity> header = ArgumentCaptor.forClass(SalesNoteEntity.class);
        verify(headerRepository).saveAndFlush(header.capture());
        assertThat(header.getValue().getId().getCan()).isEqualTo(CHANNEL);
        assertThat(header.getValue().getId().getEjealb()).isEqualTo(2026);
        assertThat(header.getValue().getId().getNumalb()).isEqualTo(100);
        assertThat(savedLines()).hasSize(2);
    }

    @Test
    @DisplayName("The creation writes the resolved payment method code into the header")
    void create_writes_the_resolved_payment_method_code() {
        stubHeaderRoundTrip();
        stubPersistedLines();
        when(paymentMethodGateway.findByName(SalesNoteMother.PAYMENT_METHOD_NAME))
                .thenReturn(Optional.of(new PaymentMethodProjection(FORPAG_CODE, "Transfer", false)));

        gateway.create(SalesNoteMother.aNote());

        assertThat(savedHeader().getCommercialConditions().getForpag()).isEqualTo(FORPAG_CODE);
    }

    @Test
    @DisplayName("The creation writes an empty payment method code when the catalogue does not know the method")
    void create_writes_an_empty_payment_method_code_when_the_method_is_unknown() {
        stubHeaderRoundTrip();
        stubPersistedLines();
        when(paymentMethodGateway.findByName(SalesNoteMother.PAYMENT_METHOD_NAME)).thenReturn(Optional.empty());

        gateway.create(SalesNoteMother.aNote());

        assertThat(savedHeader().getCommercialConditions().getForpag()).isEmpty();
    }

    @Test
    @DisplayName("The creation requests the sale identifier and writes it into the header")
    void create_requests_the_sale_identifier_and_writes_it_into_the_header() {
        stubHeaderRoundTrip();
        stubPersistedLines();
        when(counterService.nextSalesId(SalesNoteDefaults.USER_CODE)).thenReturn(ALLOCATED_ID_VENTA);

        gateway.create(SalesNoteMother.aNote());

        verify(counterService).nextSalesId(SalesNoteDefaults.USER_CODE);
        assertThat(savedHeader().getAudit().getIdventa()).isEqualTo(ALLOCATED_ID_VENTA);
    }

    @Test
    @DisplayName("The creation advances the sales note counter with the exercise and the number of the note")
    void create_advances_the_sales_note_counter_with_the_exercise_and_the_number() {
        stubHeaderRoundTrip();
        stubPersistedLines();

        gateway.create(SalesNoteMother.aNote());

        verify(counterService).advanceSalesNote(SalesNoteMother.EXERCISE, SalesNoteMother.NOTE_NUMBER,
                SalesNoteDefaults.USER_CODE);
    }

    @Test
    @DisplayName("The update of an invoiced note fails and writes nothing")
    void update_fails_on_an_invoiced_note_and_writes_nothing() {
        SalesNoteEntity stored = aStoredNote();
        stored.getBilling().setNumfac(987);
        when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, 2026, 100)).thenReturn(Optional.of(stored));

        assertThatThrownBy(() -> gateway.update(SalesNoteMother.aNote()))
                .isInstanceOf(SalesNoteAlreadyInvoicedException.class);
        verify(headerRepository, never()).save(any(SalesNoteEntity.class));
        verify(lineRepository, never()).deleteByCanAndEjealbAndNumalb(anyString(), anyInt(), anyInt());
        verify(lineRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("The update deletes the stored lines before inserting the new ones")
    void update_deletes_the_stored_lines_before_inserting_the_new_ones() {
        when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, 2026, 100))
                .thenReturn(Optional.of(aStoredNote()));
        stubPersistedLines();

        gateway.update(SalesNoteMother.aNote());

        InOrder order = inOrder(lineRepository);
        order.verify(lineRepository).deleteByCanAndEjealbAndNumalb(CHANNEL, 2026, 100);
        order.verify(lineRepository).saveAll(any());
    }

    @Test
    @DisplayName("The update inserts exactly the lines of the note")
    void update_inserts_exactly_the_lines_of_the_note() {
        when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, 2026, 100))
                .thenReturn(Optional.of(aStoredNote()));
        stubPersistedLines();
        SalesNote note = SalesNoteMother.aNote();

        gateway.update(note);

        assertThat(savedLines()).hasSize(note.lines().size());
        assertThat(savedLines().get(0).getIdentification().getNumlin()).isEqualTo(1);
        assertThat(savedLines().get(1).getIdentification().getNumlin()).isEqualTo(2);
    }

    @Test
    @DisplayName("The update keeps the stored payment method code when the method cannot be resolved")
    void update_keeps_the_stored_payment_method_code_when_the_method_is_unknown() {
        SalesNoteEntity stored = aStoredNote();
        when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, 2026, 100)).thenReturn(Optional.of(stored));
        stubPersistedLines();
        when(paymentMethodGateway.findByName(SalesNoteMother.PAYMENT_METHOD_NAME)).thenReturn(Optional.empty());

        gateway.update(SalesNoteMother.aNote());

        assertThat(stored.getCommercialConditions().getForpag()).isEqualTo(FORPAG_CODE);
    }

    @Test
    @DisplayName("The update does not request a new sale identifier nor advances the counter")
    void update_does_not_touch_the_counters() {
        when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, 2026, 100))
                .thenReturn(Optional.of(aStoredNote()));
        stubPersistedLines();

        gateway.update(SalesNoteMother.aNote());

        verify(counterService, never()).nextSalesId(anyString());
        verify(counterService, never()).advanceSalesNote(anyInt(), anyLong(), anyString());
    }

    @Test
    @DisplayName("The update keeps the sale identifier of the stored row untouched")
    void update_keeps_the_stored_sale_identifier() {
        SalesNoteEntity stored = aStoredNote();
        stored.getAudit().setIdventa(555L);
        when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, 2026, 100)).thenReturn(Optional.of(stored));
        stubPersistedLines();

        gateway.update(SalesNoteMother.aNote());

        assertThat(stored.getAudit().getIdventa()).isEqualTo(555L);
    }

    private SalesNoteEntity aStoredNote() {
        SalesNoteEntity entity = new SalesNoteEntity();
        SalesNoteEntityId id = new SalesNoteEntityId();
        id.setCan(CHANNEL);
        id.setEjealb(2026);
        id.setNumalb(100);
        entity.setId(id);
        entity.getCommercialConditions().setForpag(FORPAG_CODE);
        return entity;
    }

    private void stubHeaderRoundTrip() {
        AtomicReference<SalesNoteEntity> saved = new AtomicReference<>();
        when(headerRepository.saveAndFlush(any(SalesNoteEntity.class))).thenAnswer(invocation -> {
            SalesNoteEntity entity = invocation.getArgument(0);
            saved.set(entity);
            return entity;
        });
        when(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, 2026, 100))
                .thenAnswer(invocation -> Optional.ofNullable(saved.get()));
    }

    private void stubPersistedLines() {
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
                .thenAnswer(invocation -> saved.get() == null ? List.of() : saved.get());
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
