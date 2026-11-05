package com.digalco.erp.shared.infrastructure.erp.wingest.counter.service;

import com.digalco.erp.shared.infrastructure.erp.wingest.SharedJpaTestConfiguration;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.entity.NewContadorEntityId;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.repository.WingestNewContadorJpaRepository;
import com.digalco.erp.testsupport.mssql.AbstractMssqlIT;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@EntityScan(basePackages = "com.digalco.erp.shared.infrastructure.erp.wingest.counter.entity")
@EnableJpaRepositories(basePackages = "com.digalco.erp.shared.infrastructure.erp.wingest.counter.repository")
@Import({SharedJpaTestConfiguration.class, WingestCounterService.class})
@DisplayName("WingestCounterService (Datom-generated counter advance)")
class WingestCounterServiceIT extends AbstractMssqlIT {

    @Autowired
    private WingestCounterService service;

    @Autowired
    private WingestNewContadorJpaRepository repository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("advanceSalesNote() creates the missing row and ends holding the candidate number")
    void advanceSalesNoteCreatesTheMissingRowHoldingTheCandidateNumber() {
        NewContadorEntityId id = NewContadorEntityId.forSalesNote(2024);

        service.advanceSalesNote(2024, 100L, "datom");

        assertThat(repository.findById(id).orElseThrow().getNumero()).isEqualTo(100L);
    }

    @Test
    @DisplayName("advanceSalesNote() stores the row under the two digit fiscal exercise")
    void advanceSalesNoteStoresTheRowUnderTheTwoDigitFiscalExercise() {
        service.advanceSalesNote(2024, 100L, "datom");

        Integer eje = jdbcTemplate.queryForObject(
                "SELECT EJE AS EJE FROM newcontador WHERE CAN = 'B' AND ELEMENTO = 'NUMALBCLI'",
                Integer.class);

        assertThat(eje)
                .as("the counter row is keyed by the exercise the way Wingest stores it")
                .isEqualTo(24);
    }

    @Test
    @DisplayName("advanceSalesNote() advances the counter, ignores an out-of-order number and advances again")
    void advanceSalesNoteAdvancesIgnoresOutOfOrderAndAdvancesAgain() {
        NewContadorEntityId id = NewContadorEntityId.forPurchaseNote(2024);

        service.advancePurchaseNote(2024, 100L, "datom");
        assertThat(repository.findById(id).orElseThrow().getNumero()).isEqualTo(100L);

        service.advancePurchaseNote(2024, 50L, "datom");
        assertThat(repository.findById(id).orElseThrow().getNumero()).isEqualTo(100L);

        service.advancePurchaseNote(2024, 150L, "datom");
        assertThat(repository.findById(id).orElseThrow().getNumero()).isEqualTo(150L);
    }

    @Test
    @DisplayName("advanceCustomer() ends holding the candidate number when the row does not exist yet")
    void advanceCustomerCreatesTheMissingRowHoldingTheCandidateNumber() {
        NewContadorEntityId id = NewContadorEntityId.forCustomer();

        service.advanceCustomer(7L, "datom");

        assertThat(repository.findById(id).orElseThrow().getNumero()).isEqualTo(7L);
    }

    @Test
    @DisplayName("nextSalesId() creates the missing 'IDVENTA' key and returns 1")
    void nextSalesIdCreatesTheMissingKeyAndReturnsOne() {
        NewContadorEntityId id = NewContadorEntityId.forSalesId();
        assertThat(repository.findById(id))
                .as("the technical sequence key must not exist before the first allocation")
                .isEmpty();

        long allocated = service.nextSalesId("datom");

        assertThat(allocated).isEqualTo(1L);
        assertThat(repository.findById(id).orElseThrow().getNumero()).isEqualTo(1L);
    }

    @Test
    @DisplayName("nextSalesId() returns consecutive numbers on repeated calls")
    void nextSalesIdReturnsConsecutiveNumbersOnRepeatedCalls() {
        assertThat(service.nextSalesId("datom")).isEqualTo(1L);
        assertThat(service.nextSalesId("datom")).isEqualTo(2L);
        assertThat(service.nextSalesId("datom")).isEqualTo(3L);
    }

    @Test
    @DisplayName("nextPurchaseId(), nextShippingLineId() and nextRelatedAccount() allocate on their own keys")
    void theOtherTechnicalSequencesAllocateOnTheirOwnKeys() {
        assertThat(service.nextPurchaseId("datom")).isEqualTo(1L);
        assertThat(service.nextShippingLineId("datom")).isEqualTo(1L);
        assertThat(service.nextRelatedAccount("datom")).isEqualTo(1L);

        assertThat(service.nextPurchaseId("datom")).isEqualTo(2L);
        assertThat(repository.findById(NewContadorEntityId.forShippingLineId())
                .orElseThrow().getNumero()).isEqualTo(1L);
        assertThat(repository.findById(NewContadorEntityId.forRelatedAccount())
                .orElseThrow().getNumero()).isEqualTo(1L);
    }

    @Test
    @DisplayName("nextLineIds() reserves a consecutive block and advances the counter by the size of the block")
    void nextLineIdsReservesAConsecutiveBlockAndAdvancesTheCounter() {
        NewContadorEntityId id = NewContadorEntityId.forLineId();

        List<Long> reserved = service.nextLineIds("datom", 3);

        assertThat(reserved).hasSize(3);
        assertThat(reserved.get(2) - reserved.get(0)).isEqualTo(2L);
        assertThat(repository.findById(id).orElseThrow().getNumero()).isEqualTo(reserved.get(2));
    }

    @Test
    @DisplayName("nextLineIds() continues the block after a previous reservation")
    void nextLineIdsContinuesTheBlockAfterAPreviousReservation() {
        List<Long> first = service.nextLineIds("datom", 2);
        List<Long> second = service.nextLineIds("datom", 2);

        assertThat(second.get(0)).isEqualTo(first.get(1) + 1);
        assertThat(second.get(1)).isEqualTo(first.get(1) + 2);
    }

    @Test
    @DisplayName("nextLineIds() without lines reserves nothing")
    void nextLineIdsWithoutLinesReservesNothing() {
        assertThat(service.nextLineIds("datom", 0)).isEmpty();
    }

    @Test
    @DisplayName("nextValue() continues from a number previously advanced by Datom on the same key")
    void nextValueContinuesFromANumberPreviouslyAdvancedByDatom() {
        NewContadorEntityId id = NewContadorEntityId.forSalesId();

        service.ensureAndAdvance(id, 500L, "datom");

        assertThat(service.nextValue(id, "datom")).isEqualTo(501L);
    }

    @Test
    @DisplayName("nextSalesId() coexists with the Datom-owned customer counter without interfering")
    void nextSalesIdCoexistsWithTheDatomOwnedCustomerCounter() {
        service.advanceCustomer(100L, "datom");

        assertThat(service.nextSalesId("datom")).isEqualTo(1L);
        assertThat(service.nextSalesId("datom")).isEqualTo(2L);

        service.advanceCustomer(50L, "datom");

        assertThat(repository.findById(NewContadorEntityId.forCustomer()).orElseThrow().getNumero())
                .as("an out-of-order Datom number must not move the customer counter")
                .isEqualTo(100L);
        assertThat(service.nextSalesId("datom")).isEqualTo(3L);
    }
}
