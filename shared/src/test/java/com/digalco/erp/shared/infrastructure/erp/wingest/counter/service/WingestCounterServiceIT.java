package com.digalco.erp.shared.infrastructure.erp.wingest.counter.service;

import com.digalco.erp.shared.infrastructure.erp.wingest.SharedJpaTestConfiguration;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.entity.NewContadorEntityId;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.key.DomainCounterKey;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.key.TechnicalSequenceKey;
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
    @DisplayName("ensureAndAdvance() creates the missing row and ends holding the candidate number")
    void ensureAndAdvanceCreatesTheMissingRowHoldingTheCandidateNumber() {
        NewContadorEntityId id = DomainCounterKey.forSalesNote(2024).id();

        service.ensureAndAdvance(DomainCounterKey.forSalesNote(2024), 100L, "datom");

        assertThat(repository.findById(id).orElseThrow().getNumero()).isEqualTo(100L);
    }

    @Test
    @DisplayName("ensureAndAdvance() stores the row under the two digit fiscal exercise")
    void ensureAndAdvanceStoresTheRowUnderTheTwoDigitFiscalExercise() {
        service.ensureAndAdvance(DomainCounterKey.forSalesNote(2024), 100L, "datom");

        Integer eje = jdbcTemplate.queryForObject(
                "SELECT EJE AS EJE FROM newcontador WHERE CAN = 'B' AND ELEMENTO = 'NUMALBCLI'",
                Integer.class);

        assertThat(eje)
                .as("the counter row is keyed by the exercise the way Wingest stores it")
                .isEqualTo(24);
    }

    @Test
    @DisplayName("ensureAndAdvance() advances the counter, ignores an out-of-order number and advances again")
    void ensureAndAdvanceAdvancesIgnoresOutOfOrderAndAdvancesAgain() {
        NewContadorEntityId id = DomainCounterKey.forPurchaseNote(2024).id();

        service.ensureAndAdvance(DomainCounterKey.forPurchaseNote(2024), 100L, "datom");
        assertThat(repository.findById(id).orElseThrow().getNumero()).isEqualTo(100L);

        service.ensureAndAdvance(DomainCounterKey.forPurchaseNote(2024), 50L, "datom");
        assertThat(repository.findById(id).orElseThrow().getNumero()).isEqualTo(100L);

        service.ensureAndAdvance(DomainCounterKey.forPurchaseNote(2024), 150L, "datom");
        assertThat(repository.findById(id).orElseThrow().getNumero()).isEqualTo(150L);
    }

    @Test
    @DisplayName("ensureAndAdvance() ends holding the candidate number when the row does not exist yet")
    void ensureAndAdvanceOnTheCustomerCounterHoldsTheCandidateNumber() {
        NewContadorEntityId id = DomainCounterKey.forCustomer().id();

        service.ensureAndAdvance(DomainCounterKey.forCustomer(), 7L, "datom");

        assertThat(repository.findById(id).orElseThrow().getNumero()).isEqualTo(7L);
    }

    @Test
    @DisplayName("nextValue() creates the missing 'IDVENTA' key and returns 1")
    void nextValueCreatesTheMissingKeyAndReturnsOne() {
        NewContadorEntityId id = TechnicalSequenceKey.forSalesId().id();
        assertThat(repository.findById(id))
                .as("the technical sequence key must not exist before the first allocation")
                .isEmpty();

        long allocated = service.nextValue(TechnicalSequenceKey.forSalesId(), "datom");

        assertThat(allocated).isEqualTo(1L);
        assertThat(repository.findById(id).orElseThrow().getNumero()).isEqualTo(1L);
    }

    @Test
    @DisplayName("nextValue() returns consecutive numbers on repeated calls")
    void nextValueReturnsConsecutiveNumbersOnRepeatedCalls() {
        assertThat(service.nextValue(TechnicalSequenceKey.forSalesId(), "datom")).isEqualTo(1L);
        assertThat(service.nextValue(TechnicalSequenceKey.forSalesId(), "datom")).isEqualTo(2L);
        assertThat(service.nextValue(TechnicalSequenceKey.forSalesId(), "datom")).isEqualTo(3L);
    }

    @Test
    @DisplayName("the technical sequences allocate on their own keys")
    void theOtherTechnicalSequencesAllocateOnTheirOwnKeys() {
        assertThat(service.nextValue(TechnicalSequenceKey.forPurchaseId(), "datom")).isEqualTo(1L);
        assertThat(service.nextValue(TechnicalSequenceKey.forShippingLineId(), "datom")).isEqualTo(1L);
        assertThat(service.nextValue(TechnicalSequenceKey.forRelatedAccount(), "datom")).isEqualTo(1L);

        assertThat(service.nextValue(TechnicalSequenceKey.forPurchaseId(), "datom")).isEqualTo(2L);
        assertThat(repository.findById(TechnicalSequenceKey.forShippingLineId().id())
                .orElseThrow().getNumero()).isEqualTo(1L);
        assertThat(repository.findById(TechnicalSequenceKey.forRelatedAccount().id())
                .orElseThrow().getNumero()).isEqualTo(1L);
    }

    @Test
    @DisplayName("nextLineIds() reserves a consecutive block and advances the counter by the size of the block")
    void nextLineIdsReservesAConsecutiveBlockAndAdvancesTheCounter() {
        NewContadorEntityId id = TechnicalSequenceKey.forLineId().id();

        List<Long> reserved = service.nextLineIds(TechnicalSequenceKey.forLineId(), 3, "datom");

        assertThat(reserved).hasSize(3);
        assertThat(reserved.get(2) - reserved.get(0)).isEqualTo(2L);
        assertThat(repository.findById(id).orElseThrow().getNumero()).isEqualTo(reserved.get(2));
    }

    @Test
    @DisplayName("nextLineIds() continues the block after a previous reservation")
    void nextLineIdsContinuesTheBlockAfterAPreviousReservation() {
        List<Long> first = service.nextLineIds(TechnicalSequenceKey.forLineId(), 2, "datom");
        List<Long> second = service.nextLineIds(TechnicalSequenceKey.forLineId(), 2, "datom");

        assertThat(second.get(0)).isEqualTo(first.get(1) + 1);
        assertThat(second.get(1)).isEqualTo(first.get(1) + 2);
    }

    @Test
    @DisplayName("nextLineIds() without lines reserves nothing")
    void nextLineIdsWithoutLinesReservesNothing() {
        assertThat(service.nextLineIds(TechnicalSequenceKey.forLineId(), 0, "datom")).isEmpty();
    }

    @Test
    @DisplayName("a domain counter and a technical sequence are independent rows")
    void domainCounterAndTechnicalSequenceAreIndependentRows() {
        NewContadorEntityId domainId = DomainCounterKey.forCustomer().id();
        NewContadorEntityId technicalId = TechnicalSequenceKey.forSalesId().id();

        service.ensureAndAdvance(DomainCounterKey.forCustomer(), 500L, "datom");

        assertThat(service.nextValue(TechnicalSequenceKey.forSalesId(), "datom"))
                .as("the technical sequence starts from zero, the domain counter does not feed it")
                .isEqualTo(1L);
        assertThat(repository.findById(domainId).orElseThrow().getNumero()).isEqualTo(500L);
        assertThat(repository.findById(technicalId).orElseThrow().getNumero()).isEqualTo(1L);
    }

    @Test
    @DisplayName("the technical sequence coexists with the Datom-owned customer counter without interfering")
    void technicalSequenceCoexistsWithTheDatomOwnedCustomerCounter() {
        service.ensureAndAdvance(DomainCounterKey.forCustomer(), 100L, "datom");

        assertThat(service.nextValue(TechnicalSequenceKey.forSalesId(), "datom")).isEqualTo(1L);
        assertThat(service.nextValue(TechnicalSequenceKey.forSalesId(), "datom")).isEqualTo(2L);

        service.ensureAndAdvance(DomainCounterKey.forCustomer(), 50L, "datom");

        assertThat(repository.findById(DomainCounterKey.forCustomer().id()).orElseThrow().getNumero())
                .as("an out-of-order Datom number must not move the customer counter")
                .isEqualTo(100L);
        assertThat(service.nextValue(TechnicalSequenceKey.forSalesId(), "datom")).isEqualTo(3L);
    }
}
