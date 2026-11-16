package com.digalco.erp.sales.note.infrastructure.erp.wingest.gateway;

import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.entities.SalesNoteLine;
import com.digalco.erp.sales.note.domain.valueobjects.LineRole;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteLineEntityMapper;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.repository.WingestSalesNoteJpaRepository;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.repository.WingestSalesNoteLineJpaRepository;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.key.TechnicalSequenceKey;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.service.WingestCounterService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DataJpaTest
@ActiveProfiles("test")
class WingestSalesNoteGatewaySliceTest {

    // The counter table of the shared module is not part of this slice, so the counter service
    // is a test double that hands back a fixed sale identifier.
    private static final long ALLOCATED_ID_VENTA = 777L;

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private WingestSalesNoteJpaRepository headerRepository;

    @Autowired
    private WingestSalesNoteLineJpaRepository lineRepository;

    private final WingestCounterService counterService = mock(WingestCounterService.class);

    // The counter hands back consecutive blocks, the way the real service reserves them.
    private final AtomicLong reservedLineIds = new AtomicLong();

    private WingestSalesNoteGateway gateway;

    @BeforeEach
    void setUp() {
        when(counterService.nextValue(any(TechnicalSequenceKey.class), anyString())).thenReturn(ALLOCATED_ID_VENTA);
        when(counterService.nextLineIds(any(TechnicalSequenceKey.class), anyInt(), anyString())).thenAnswer(invocation -> {
            int count = invocation.getArgument(1);
            List<Long> reserved = new ArrayList<>();
            for (int index = 0; index < count; index++) {
                reserved.add(reservedLineIds.incrementAndGet());
            }
            return reserved;
        });
        gateway = new WingestSalesNoteGateway(headerRepository, lineRepository, counterService);
    }

    // The projection the application layer hands to the adapter: the code of the projection is
    // the payment method code of the row.
    private static PaymentMethodProjection projection() {
        return new PaymentMethodProjection("00", SalesNoteMother.PAYMENT_METHOD_NAME, false);
    }

    @Test
    @DisplayName("The creation stores the header and every line, and the line resolves its header")
    void create_stores_the_header_and_every_line() {

        gateway.create(SalesNoteMother.aNote(), projection(), null);
        entityManager.flush();
        entityManager.clear();

        Optional<SalesNoteEntity> header = headerRepository.findByIdCanAndIdEjealbAndIdNumalb("B", 26, 100);
        assertThat(header).isPresent();
        List<SalesNoteLineEntity> lines = lineRepository
                .findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                        "B", 26, 100);
        assertThat(lines).hasSize(2);
        assertThat(lines.get(0).getNote()).isNotNull();
        assertThat(lines.get(0).getNote().getId().getCan()).isEqualTo("B");
        assertThat(lines.get(0).getNote().getId().getEjealb()).isEqualTo(26);
        assertThat(lines.get(0).getNote().getId().getNumalb()).isEqualTo(100);
    }

    @Test
    @DisplayName("The creation returns the note rehydrated from the persisted rows")
    void create_returns_the_rehydrated_note() {
        SalesNote rehydrated = gateway.create(SalesNoteMother.aNote(), projection(), null);

        assertThat(rehydrated.lines()).hasSize(2);
        assertThat(rehydrated.lines().get(0).sku().value()).isEqualTo("SKU-1");
        assertThat(rehydrated.lines().get(0).quantity().value()).isEqualByComparingTo("1.000");
        assertThat(rehydrated.totals().total().value()).isEqualByComparingTo("231.00");
        assertThat(rehydrated.totals().taxableBase().value()).isEqualByComparingTo("200.00");
    }

    @Test
    @DisplayName("The read path of a legacy row without the envelope degrades to standalone lines")
    void the_read_path_of_a_legacy_row_degrades_to_standalone_lines() {
        gateway.create(SalesNoteMother.aNoteWithAHierarchicalEquipment(), projection(), null);
        entityManager.flush();
        entityManager.clear();
        // A row written before the envelope existed carries no hierarchy metadata at all.
        List<SalesNoteLineEntity> stored = lineRepository
                .findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                        "B", 26, SalesNoteMother.HIERARCHICAL_NOTE_NUMBER);
        stored.forEach(line -> line.getItem().setComentar(""));
        entityManager.flush();
        entityManager.clear();

        List<SalesNoteLineEntity> reread = lineRepository
                .findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                        "B", 26, SalesNoteMother.HIERARCHICAL_NOTE_NUMBER);
        List<SalesNoteLine> lines = SalesNoteLineEntityMapper.toDomain(reread, Currency.EUR,
                BigDecimal.ONE, null);

        assertThat(lines).hasSize(3);
        assertThat(lines)
                .as("a row without the envelope degrades to standalone, it never throws")
                .allMatch(line -> line.role() == LineRole.STANDALONE);
    }

    @Test
    @DisplayName("The creation stores the allocated sale identifier in the header")
    void create_stores_the_allocated_sale_identifier() {
        gateway.create(SalesNoteMother.aNote(), projection(), null);
        entityManager.flush();
        entityManager.clear();

        SalesNoteEntity reloaded = headerRepository.findByIdCanAndIdEjealbAndIdNumalb("B", 26, 100).orElseThrow();
        assertThat(reloaded.getAudit().getIdventa()).isEqualTo(ALLOCATED_ID_VENTA);
    }

    @Test
    @DisplayName("The update keeps the sale identifier of the stored row")
    void update_keeps_the_sale_identifier_of_the_stored_row() {
        gateway.create(SalesNoteMother.aNote(), projection(), null);
        entityManager.flush();
        entityManager.clear();

        gateway.update(SalesNoteMother.aNoteWithASingleLine(), projection(), null);
        entityManager.flush();
        entityManager.clear();

        SalesNoteEntity reloaded = headerRepository.findByIdCanAndIdEjealbAndIdNumalb("B", 26, 100).orElseThrow();
        assertThat(reloaded.getAudit().getIdventa()).isEqualTo(ALLOCATED_ID_VENTA);
    }

    @Test
    @DisplayName("The update rewrites the lines and keeps the billing state of the stored row")
    void update_rewrites_the_lines_and_keeps_the_billing_state() {
        gateway.create(SalesNoteMother.aNote(), projection(), null);
        SalesNoteEntity stored = headerRepository.findByIdCanAndIdEjealbAndIdNumalb("B", 26, 100).orElseThrow();
        stored.getBilling().setEjefac(2026);
        stored.getAudit().setIdventa(555L);
        entityManager.flush();
        entityManager.clear();

        gateway.update(SalesNoteMother.aNoteWithASingleLine(), projection(), null);
        entityManager.flush();
        entityManager.clear();

        List<SalesNoteLineEntity> lines = lineRepository
                .findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                        "B", 26, 100);
        assertThat(lines).hasSize(1);
        assertThat(lines.get(0).getIdentification().getNumlin()).isEqualTo(1);
        SalesNoteEntity reloaded = headerRepository.findByIdCanAndIdEjealbAndIdNumalb("B", 26, 100).orElseThrow();
        assertThat(reloaded.getReferences().getUltlin()).isEqualTo(1L);
        assertThat(reloaded.getBilling().getNumfac()).isZero();
        assertThat(reloaded.getBilling().getEjefac()).isEqualTo(2026);
        assertThat(reloaded.getAudit().getIdventa()).isEqualTo(555L);
    }

    @Test
    @DisplayName("The update keeps the row identity and the line identifier of the line that survives")
    void update_keeps_the_identity_and_the_line_identifier_of_the_surviving_line() {
        gateway.create(SalesNoteMother.aNote(), projection(), null);
        entityManager.flush();
        entityManager.clear();
        SalesNoteLineEntity stored = lineRepository
                .findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                        "B", 26, 100).get(0);
        Integer idrecno = stored.getIdrecno();
        Integer idlinea = stored.getIdentification().getIdlinea();

        gateway.update(SalesNoteMother.aNoteWithASingleLine(), projection(), null);
        entityManager.flush();
        entityManager.clear();

        List<SalesNoteLineEntity> lines = lineRepository
                .findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                        "B", 26, 100);
        assertThat(lines).hasSize(1);
        assertThat(lines.get(0).getIdrecno()).isEqualTo(idrecno);
        assertThat(lines.get(0).getIdentification().getIdlinea()).isEqualTo(idlinea);
    }

    @Test
    @DisplayName("The update rewrites the data of the line that survives")
    void update_rewrites_the_data_of_the_line_that_survives() {
        gateway.create(SalesNoteMother.aNote(), projection(), null);
        entityManager.flush();
        entityManager.clear();

        gateway.update(SalesNoteMother.aNoteWithASingleLine(), projection(), null);
        entityManager.flush();
        entityManager.clear();

        SalesNoteLineEntity line = lineRepository
                .findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                        "B", 26, 100).get(0);
        assertThat(line.getItem().getDesmod()).isEqualTo("Description 1");
        assertThat(line.getPricing().getPreven()).isEqualByComparingTo("100.000000");
    }

    @Test
    @DisplayName("The update gives the added line a new line identifier")
    void update_gives_the_added_line_a_new_line_identifier() {
        gateway.create(SalesNoteMother.aNoteWithASingleLine(), projection(), null);
        entityManager.flush();
        entityManager.clear();
        Integer storedIdlinea = lineRepository
                .findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                        "B", 26, 100).get(0).getIdentification().getIdlinea();

        gateway.update(SalesNoteMother.aNote(), projection(), null);
        entityManager.flush();
        entityManager.clear();

        List<SalesNoteLineEntity> lines = lineRepository
                .findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                        "B", 26, 100);
        assertThat(lines).hasSize(2);
        assertThat(lines.get(0).getIdentification().getIdlinea()).isEqualTo(storedIdlinea);
        assertThat(lines.get(1).getIdentification().getIdlinea()).isNotEqualTo(storedIdlinea);
    }

    @Test
    @DisplayName("The creation of a EUR note persists zero, never null, in every div column")
    void create_of_a_euro_note_persists_zero_in_the_div_columns() {

        gateway.create(SalesNoteMother.aNote(), projection(), null);
        entityManager.flush();
        entityManager.clear();

        SalesNoteEntity reloaded = headerRepository.findByIdCanAndIdEjealbAndIdNumalb("B", 26, 100).orElseThrow();
        assertThat(reloaded.getForeignCurrency()).isNotNull();
        assertThat(reloaded.getForeignCurrency().getTotdiv()).isEqualByComparingTo("0.000000");
        assertThat(reloaded.getForeignCurrency().getGasfindiv()).isEqualByComparingTo("0.000000");
        assertThat(reloaded.getForeignCurrency().getImpbas1div()).isEqualByComparingTo("0.000000");
        assertThat(reloaded.getForeignCurrency().getImpiva1div()).isEqualByComparingTo("0.000000");
        assertThat(reloaded.getForeignCurrency().getImprec1div()).isEqualByComparingTo("0.000000");
    }

    @Test
    @DisplayName("The creation of a USD note persists the document amounts in the div columns")
    void create_of_a_usd_note_persists_the_document_amounts_in_the_div_columns() {

        gateway.create(SalesNoteMother.aUsdNote(), projection(), null);
        entityManager.flush();
        entityManager.clear();

        SalesNoteEntity reloaded = headerRepository.findByIdCanAndIdEjealbAndIdNumalb("B", 26, 100).orElseThrow();
        assertThat(reloaded.getForeignCurrency()).isNotNull();
        assertThat(reloaded.getForeignCurrency().getTotdiv()).isEqualByComparingTo("233.750000");
        assertThat(reloaded.getForeignCurrency().getImpbas1div()).isEqualByComparingTo("125.000000");
        assertThat(reloaded.getForeignCurrency().getImpbas2div()).isEqualByComparingTo("75.000000");
        assertThat(reloaded.getForeignCurrency().getImpiva1div()).isEqualByComparingTo("26.250000");
        assertThat(reloaded.getForeignCurrency().getImpiva2div()).isEqualByComparingTo("7.500000");
    }

    @Test
    @DisplayName("The update of a USD note with a EUR note writes zero in every div column")
    void update_of_a_usd_note_with_a_euro_note_writes_zero_in_the_div_columns() {
        gateway.create(SalesNoteMother.aUsdNote(), projection(), null);
        entityManager.flush();
        entityManager.clear();

        gateway.update(SalesNoteMother.aNote(), projection(), null);
        entityManager.flush();
        entityManager.clear();

        SalesNoteEntity reloaded = headerRepository.findByIdCanAndIdEjealbAndIdNumalb("B", 26, 100).orElseThrow();
        assertThat(reloaded.getForeignCurrency()).isNotNull();
        assertThat(reloaded.getForeignCurrency().getTotdiv()).isEqualByComparingTo("0.000000");
        assertThat(reloaded.getForeignCurrency().getGasfindiv()).isEqualByComparingTo("0.000000");
        assertThat(reloaded.getForeignCurrency().getImpbas1div()).isEqualByComparingTo("0.000000");
        assertThat(reloaded.getForeignCurrency().getImpiva1div()).isEqualByComparingTo("0.000000");
        assertThat(reloaded.getForeignCurrency().getImprec1div()).isEqualByComparingTo("0.000000");
    }
}
