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
import org.springframework.test.context.ActiveProfiles;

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

    @Test
    @DisplayName("advanceSalesNote() creates the missing row and ends holding the candidate number")
    void advanceSalesNoteCreatesTheMissingRowHoldingTheCandidateNumber() {
        NewContadorEntityId id = NewContadorEntityId.forSalesNote(2024);

        service.advanceSalesNote(2024, 100L, "datom");

        assertThat(repository.findById(id).orElseThrow().getNumero()).isEqualTo(100L);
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
}
