package com.digalco.erp.sales.note.infrastructure.erp.wingest.gateway;

import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.repository.WingestSalesNoteJpaRepository;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.repository.WingestSalesNoteLineJpaRepository;
import com.digalco.erp.shared.application.ports.ErpPaymentMethodGateway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DataJpaTest
@ActiveProfiles("test")
class WingestSalesNoteGatewaySliceTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private WingestSalesNoteJpaRepository headerRepository;

    @Autowired
    private WingestSalesNoteLineJpaRepository lineRepository;

    private final ErpPaymentMethodGateway paymentMethodGateway = mock(ErpPaymentMethodGateway.class);

    private WingestSalesNoteGateway gateway;

    @BeforeEach
    void setUp() {
        gateway = new WingestSalesNoteGateway(headerRepository, lineRepository, paymentMethodGateway);
    }

    @Test
    @DisplayName("The creation stores the header and every line, and the line resolves its header")
    void create_stores_the_header_and_every_line() {
        when(paymentMethodGateway.findByName(anyString())).thenReturn(Optional.empty());

        gateway.create(SalesNoteMother.aNote());
        entityManager.flush();
        entityManager.clear();

        Optional<SalesNoteEntity> header = headerRepository.findByIdCanAndIdEjealbAndIdNumalb("B", 2026, 100);
        assertThat(header).isPresent();
        List<SalesNoteLineEntity> lines = lineRepository
                .findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                        "B", 2026, 100);
        assertThat(lines).hasSize(2);
        assertThat(lines.get(0).getNote()).isNotNull();
        assertThat(lines.get(0).getNote().getId().getCan()).isEqualTo("B");
        assertThat(lines.get(0).getNote().getId().getEjealb()).isEqualTo(2026);
        assertThat(lines.get(0).getNote().getId().getNumalb()).isEqualTo(100);
    }

    @Test
    @DisplayName("The update rewrites the lines and keeps the billing state of the stored row")
    void update_rewrites_the_lines_and_keeps_the_billing_state() {
        when(paymentMethodGateway.findByName(anyString())).thenReturn(Optional.empty());
        gateway.create(SalesNoteMother.aNote());
        SalesNoteEntity stored = headerRepository.findByIdCanAndIdEjealbAndIdNumalb("B", 2026, 100).orElseThrow();
        stored.getBilling().setEjefac(2026);
        stored.getAudit().setIdventa(555L);
        entityManager.flush();
        entityManager.clear();

        gateway.update(SalesNoteMother.aNoteWithASingleLine());
        entityManager.flush();
        entityManager.clear();

        List<SalesNoteLineEntity> lines = lineRepository
                .findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
                        "B", 2026, 100);
        assertThat(lines).hasSize(1);
        assertThat(lines.get(0).getIdentification().getNumlin()).isEqualTo(1);
        SalesNoteEntity reloaded = headerRepository.findByIdCanAndIdEjealbAndIdNumalb("B", 2026, 100).orElseThrow();
        assertThat(reloaded.getReferences().getUltlin()).isEqualTo(1L);
        assertThat(reloaded.getBilling().getNumfac()).isZero();
        assertThat(reloaded.getBilling().getEjefac()).isEqualTo(2026);
        assertThat(reloaded.getAudit().getIdventa()).isEqualTo(555L);
    }

    @Test
    @DisplayName("The creation of a EUR note persists zero, never null, in every div column")
    void create_of_a_euro_note_persists_zero_in_the_div_columns() {
        when(paymentMethodGateway.findByName(anyString())).thenReturn(Optional.empty());

        gateway.create(SalesNoteMother.aNote());
        entityManager.flush();
        entityManager.clear();

        SalesNoteEntity reloaded = headerRepository.findByIdCanAndIdEjealbAndIdNumalb("B", 2026, 100).orElseThrow();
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
        when(paymentMethodGateway.findByName(anyString())).thenReturn(Optional.empty());

        gateway.create(SalesNoteMother.aUsdNote());
        entityManager.flush();
        entityManager.clear();

        SalesNoteEntity reloaded = headerRepository.findByIdCanAndIdEjealbAndIdNumalb("B", 2026, 100).orElseThrow();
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
        when(paymentMethodGateway.findByName(anyString())).thenReturn(Optional.empty());
        gateway.create(SalesNoteMother.aUsdNote());
        entityManager.flush();
        entityManager.clear();

        gateway.update(SalesNoteMother.aNote());
        entityManager.flush();
        entityManager.clear();

        SalesNoteEntity reloaded = headerRepository.findByIdCanAndIdEjealbAndIdNumalb("B", 2026, 100).orElseThrow();
        assertThat(reloaded.getForeignCurrency()).isNotNull();
        assertThat(reloaded.getForeignCurrency().getTotdiv()).isEqualByComparingTo("0.000000");
        assertThat(reloaded.getForeignCurrency().getGasfindiv()).isEqualByComparingTo("0.000000");
        assertThat(reloaded.getForeignCurrency().getImpbas1div()).isEqualByComparingTo("0.000000");
        assertThat(reloaded.getForeignCurrency().getImpiva1div()).isEqualByComparingTo("0.000000");
        assertThat(reloaded.getForeignCurrency().getImprec1div()).isEqualByComparingTo("0.000000");
    }
}
