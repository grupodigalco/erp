package com.digalco.erp.purchase.note.infrastructure.erp.wingest.gateway;

import com.digalco.erp.purchase.note.application.usecase.PurchaseNoteAlreadyInvoicedException;
import com.digalco.erp.purchase.note.domain.model.PurchaseNote;
import com.digalco.erp.purchase.note.domain.model.vo.PurchaseNoteId;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.PurchaseNoteMother;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteEntity;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteLineEntity;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.repository.PurchaseNoteBillingStatus;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.repository.WingestPurchaseNoteJpaRepository;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.repository.WingestPurchaseNoteLineJpaRepository;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.domain.valueobjects.billing.BillingSeries;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.key.TechnicalSequenceKey;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.service.WingestCounterService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DataJpaTest
@ActiveProfiles("test")
class WingestPurchaseNoteGatewaySliceTest {

    // The counter table of the shared module is not part of this slice, so the counter service
    // is a test double that hands back a fixed purchase identifier.
    private static final long ALLOCATED_ID_COMPRA = 777L;

    private static final String CHANNEL = "B";

    private static final int STORED_EXERCISE = 26;

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private WingestPurchaseNoteJpaRepository headerRepository;

    @Autowired
    private WingestPurchaseNoteLineJpaRepository lineRepository;

    private final WingestCounterService counterService = mock(WingestCounterService.class);

    // The counter hands back consecutive blocks, the way the real service reserves them.
    private final AtomicLong reservedLineIds = new AtomicLong();

    private WingestPurchaseNoteGateway gateway;

    @BeforeEach
    void setUp() {
        when(counterService.nextValue(any(TechnicalSequenceKey.class), anyString())).thenReturn(ALLOCATED_ID_COMPRA);
        when(counterService.nextLineIds(any(TechnicalSequenceKey.class), anyInt(), anyString())).thenAnswer(invocation -> {
            int count = invocation.getArgument(1);
            List<Long> reserved = new ArrayList<>();
            for (int index = 0; index < count; index++) {
                reserved.add(reservedLineIds.incrementAndGet());
            }
            return reserved;
        });
        gateway = new WingestPurchaseNoteGateway(headerRepository, lineRepository, counterService);
    }

    @Test
    @DisplayName("The creation returns the note rehydrated from the persisted rows")
    void save_returns_the_rehydrated_note() {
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
    @DisplayName("The update returns the note rehydrated from the persisted rows")
    void save_of_an_existing_note_returns_the_rehydrated_note() {
        gateway.save(PurchaseNoteMother.aNoteWithASingleLine(), aProjection());
        entityManager.flush();
        entityManager.clear();

        PurchaseNote rehydrated = gateway.save(PurchaseNoteMother.aNote(), aProjection());

        assertThat(rehydrated.lines()).hasSize(2);
        assertThat(rehydrated.lines().get(0).sku().value()).isEqualTo("ART-1");
        assertThat(rehydrated.lines().get(1).sku().value()).isEqualTo("ART-2");
    }

    @Test
    @DisplayName("The creation stores the header and every line, readable by the natural key")
    void save_stores_the_header_and_every_line() {
        gateway.save(PurchaseNoteMother.aNote(), aProjection());
        entityManager.flush();
        entityManager.clear();

        Optional<PurchaseNoteEntity> header = headerRepository
                .findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, PurchaseNoteMother.NOTE_NUMBER);
        assertThat(header).isPresent();
        List<PurchaseNoteLineEntity> lines = storedLines();
        assertThat(lines).hasSize(2);
        assertThat(lines.get(0).getNote()).isNotNull();
        assertThat(lines.get(0).getNote().getId().getCan()).isEqualTo(CHANNEL);
        assertThat(lines.get(0).getItem().getCodart()).isEqualTo("ART-1");
        assertThat(lines.get(0).getPricing().getSubtot()).isEqualByComparingTo("30.00");
    }

    @Test
    @DisplayName("The stored exercise is the two digit form of the domain exercise")
    void save_stores_the_two_digit_exercise() {
        gateway.save(PurchaseNoteMother.aNote(), aProjection());
        entityManager.flush();
        entityManager.clear();

        PurchaseNoteEntity reloaded = reloadedHeader();
        assertThat(reloaded.getId().getEjealb()).isEqualTo(STORED_EXERCISE);
        assertThat(storedLines().get(0).getIdentification().getEjealb()).isEqualTo(STORED_EXERCISE);
    }

    @Test
    @DisplayName("The stored purchase identifier is the allocated one")
    void save_stores_the_allocated_purchase_identifier() {
        gateway.save(PurchaseNoteMother.aNote(), aProjection());
        entityManager.flush();
        entityManager.clear();

        assertThat(reloadedHeader().getAudit().getIdcompra()).isEqualTo(ALLOCATED_ID_COMPRA);
    }

    @Test
    @DisplayName("The billing projection reports the invoice state of the stored row")
    void the_billing_projection_reports_the_invoice_state() {
        gateway.save(PurchaseNoteMother.aNote(), aProjection());
        entityManager.flush();
        entityManager.clear();

        PurchaseNoteBillingStatus status = headerRepository
                .findBillingStatusByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE,
                        PurchaseNoteMother.NOTE_NUMBER)
                .orElseThrow();
        assertThat(status.invoiced()).isFalse();
        assertThat(status.total()).isEqualByComparingTo("60.50");
    }

    @Test
    @DisplayName("The update keeps the row identity and the line identifier of the surviving line")
    void save_of_an_existing_note_keeps_the_identity_of_the_surviving_line() {
        gateway.save(PurchaseNoteMother.aNoteWithASingleLine(), aProjection());
        entityManager.flush();
        entityManager.clear();
        PurchaseNoteLineEntity stored = storedLines().get(0);
        Integer idrecno = stored.getIdrecno();
        Integer idlinea = stored.getIdentification().getIdlinea();

        gateway.save(PurchaseNoteMother.aNote(), aProjection());
        entityManager.flush();
        entityManager.clear();

        List<PurchaseNoteLineEntity> lines = storedLines();
        assertThat(lines).hasSize(2);
        assertThat(lines.get(0).getIdrecno()).isEqualTo(idrecno);
        assertThat(lines.get(0).getIdentification().getIdlinea()).isEqualTo(idlinea);
    }

    @Test
    @DisplayName("The update gives the added line a new line identifier")
    void save_of_an_existing_note_gives_the_added_line_a_new_identifier() {
        gateway.save(PurchaseNoteMother.aNoteWithASingleLine(), aProjection());
        entityManager.flush();
        entityManager.clear();
        Integer storedIdlinea = storedLines().get(0).getIdentification().getIdlinea();

        gateway.save(PurchaseNoteMother.aNote(), aProjection());
        entityManager.flush();
        entityManager.clear();

        List<PurchaseNoteLineEntity> lines = storedLines();
        assertThat(lines).hasSize(2);
        assertThat(lines.get(0).getIdentification().getIdlinea()).isEqualTo(storedIdlinea);
        assertThat(lines.get(1).getIdentification().getIdlinea()).isNotEqualTo(storedIdlinea);
    }

    @Test
    @DisplayName("The save of an invoiced note refuses to write")
    void save_of_an_invoiced_note_refuses_to_write() {
        gateway.save(PurchaseNoteMother.aNote(), aProjection());
        entityManager.flush();
        entityManager.clear();
        PurchaseNoteEntity stored = reloadedHeader();
        stored.getBilling().setNumfac(987);
        entityManager.flush();
        entityManager.clear();

        assertThatThrownBy(() -> gateway.save(PurchaseNoteMother.aNote(), aProjection()))
                .isInstanceOf(PurchaseNoteAlreadyInvoicedException.class);

        assertThat(reloadedHeader().getBilling().getNumfac()).isEqualTo(987);
    }

    @Test
    @DisplayName("A stored note exists in the ERP")
    void exists_reports_a_stored_note() {
        gateway.save(PurchaseNoteMother.aNote(), aProjection());
        entityManager.flush();
        entityManager.clear();

        assertThat(gateway.exists(PurchaseNoteId.create(26, PurchaseNoteMother.NOTE_NUMBER))).isTrue();
    }

    @Test
    @DisplayName("A note that was never stored does not exist in the ERP")
    void exists_reports_a_note_that_was_never_stored() {
        assertThat(gateway.exists(PurchaseNoteId.create(26, PurchaseNoteMother.NOTE_NUMBER))).isFalse();
    }

    @Test
    @DisplayName("The deletion removes the header row and every line row")
    void delete_removes_the_header_and_every_line() {
        gateway.save(PurchaseNoteMother.aNote(), aProjection());
        entityManager.flush();
        entityManager.clear();

        gateway.delete(PurchaseNoteId.create(26, PurchaseNoteMother.NOTE_NUMBER));
        entityManager.flush();
        entityManager.clear();

        assertThat(headerRepository.findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE,
                PurchaseNoteMother.NOTE_NUMBER)).isEmpty();
        assertThat(storedLines()).isEmpty();
    }

    @Test
    @DisplayName("The deletion of an invoiced note fails and leaves the header and the lines in place")
    void delete_of_an_invoiced_note_leaves_the_header_and_the_lines_in_place() {
        gateway.save(PurchaseNoteMother.aNote(), aProjection());
        entityManager.flush();
        entityManager.clear();
        PurchaseNoteEntity stored = reloadedHeader();
        stored.getBilling().setNumfac(987);
        entityManager.flush();
        entityManager.clear();

        assertThatThrownBy(() -> gateway.delete(PurchaseNoteId.create(26, PurchaseNoteMother.NOTE_NUMBER)))
                .isInstanceOf(PurchaseNoteAlreadyInvoicedException.class);

        assertThat(reloadedHeader().getBilling().getNumfac()).isEqualTo(987);
        assertThat(storedLines()).hasSize(2);
    }

    // The catalogue row the payload resolves to: the name is long, the code is the two
    // characters the FORPAG column holds.
    private static PaymentMethodProjection aProjection() {
        return new PaymentMethodProjection(PurchaseNoteMother.PAYMENT_METHOD_CODE,
                PurchaseNoteMother.PAYMENT_METHOD_NAME, false);
    }

    private PurchaseNoteEntity reloadedHeader() {
        return headerRepository
                .findByIdCanAndIdEjealbAndIdNumalb(CHANNEL, STORED_EXERCISE, PurchaseNoteMother.NOTE_NUMBER)
                .orElseThrow();
    }

    private List<PurchaseNoteLineEntity> storedLines() {
        return lineRepository
                .findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                        CHANNEL, STORED_EXERCISE, PurchaseNoteMother.NOTE_NUMBER);
    }
}
