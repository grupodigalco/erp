package com.digalco.erp.shared.infrastructure.erp.wingest.counter.repository;

import com.digalco.erp.shared.infrastructure.erp.wingest.SharedJpaTestConfiguration;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.entity.NewContadorEntity;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.entity.NewContadorEntityId;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.key.DomainCounterKey;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.key.TechnicalSequenceKey;
import com.digalco.erp.testsupport.mssql.AbstractMssqlIT;
import jakarta.persistence.EntityManager;
import jakarta.persistence.FlushModeType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@EntityScan(basePackages = "com.digalco.erp.shared.infrastructure.erp.wingest.counter.entity")
@EnableJpaRepositories(basePackages = "com.digalco.erp.shared.infrastructure.erp.wingest.counter.repository")
@Import(SharedJpaTestConfiguration.class)
@DisplayName("WingestNewContadorJpaRepository (atomic conditional counter advance)")
class WingestNewContadorJpaRepositoryIT extends AbstractMssqlIT {

    @Autowired
    private WingestNewContadorJpaRepository repository;

    @Autowired
    private EntityManager entityManager;

    @Test
    @DisplayName("advanceIfGreater() moves the counter forward when the candidate number is greater")
    void advanceIfGreaterMovesTheCounterForward() {
        NewContadorEntityId id = DomainCounterKey.forSalesNote(2024).id();
        repository.save(new NewContadorEntity(id, 50L, "datom"));

        int updated = repository.advanceIfGreater(id, 100L, "datom");

        assertThat(updated).isEqualTo(1);
        assertThat(repository.findById(id).orElseThrow().getNumero()).isEqualTo(100L);
    }

    @Test
    @DisplayName("advanceIfGreater() does not move the counter backwards when the candidate number is lower")
    void advanceIfGreaterDoesNotMoveTheCounterBackwards() {
        NewContadorEntityId id = DomainCounterKey.forPurchaseNote(2024).id();
        repository.save(new NewContadorEntity(id, 100L, "datom"));

        int updated = repository.advanceIfGreater(id, 50L, "datom");

        assertThat(updated).isZero();
        assertThat(repository.findById(id).orElseThrow().getNumero()).isEqualTo(100L);
    }

    @Test
    @DisplayName("advanceIfGreater() ignores a candidate number equal to the stored one")
    void advanceIfGreaterIgnoresAnEqualCandidateNumber() {
        NewContadorEntityId id = DomainCounterKey.forCustomer().id();
        repository.save(new NewContadorEntity(id, 100L, "datom"));

        int updated = repository.advanceIfGreater(id, 100L, "datom");

        assertThat(updated).isZero();
        assertThat(repository.findById(id).orElseThrow().getNumero()).isEqualTo(100L);
    }

    @Test
    @DisplayName("advanceIfGreater() flushes a pending insert before the bulk update, so a fresh row is advanced")
    void advanceIfGreaterFlushesAPendingInsertBeforeTheBulkUpdate() {
        NewContadorEntityId id = DomainCounterKey.forProvider().id();
        // COMMIT flush mode disables the automatic flush before the query, so
        // only the repository's own flushAutomatically can push the pending
        // INSERT into the database before the bulk UPDATE runs.
        entityManager.setFlushMode(FlushModeType.COMMIT);
        repository.save(new NewContadorEntity(id, 0L, "datom"));

        int updated = repository.advanceIfGreater(id, 100L, "datom");

        assertThat(updated).isEqualTo(1);
        entityManager.flush();
        assertThat(repository.findById(id).orElseThrow().getNumero()).isEqualTo(100L);
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @DisplayName("advanceIfGreater() runs in its own transaction when the caller has none")
    void advanceIfGreaterRunsInItsOwnTransactionWhenTheCallerHasNone() {
        NewContadorEntityId id = DomainCounterKey.forSalesNote(2077).id();
        repository.save(new NewContadorEntity(id, 50L, "datom"));

        int updated = repository.advanceIfGreater(id, 100L, "datom");

        assertThat(updated).isEqualTo(1);
        assertThat(repository.findById(id).orElseThrow().getNumero()).isEqualTo(100L);
    }

    @Test
    @DisplayName("increment() moves the counter forward by one and stamps the modifier")
    void incrementMovesTheCounterForwardByOne() {
        NewContadorEntityId id = TechnicalSequenceKey.forSalesId().id();
        repository.save(new NewContadorEntity(id, 41L, "datom"));

        int updated = repository.increment(id, "bridge");

        assertThat(updated).isEqualTo(1);
        assertThat(repository.findById(id).orElseThrow().getNumero()).isEqualTo(42L);
        assertThat(repository.findById(id).orElseThrow().getModificadoPor()).isEqualTo("bridge");
    }

    @Test
    @DisplayName("increment() flushes a pending insert before the bulk update, so a fresh row is incremented")
    void incrementFlushesAPendingInsertBeforeTheBulkUpdate() {
        NewContadorEntityId id = TechnicalSequenceKey.forShippingLineId().id();
        entityManager.setFlushMode(FlushModeType.COMMIT);
        repository.save(new NewContadorEntity(id, 0L, "datom"));

        int updated = repository.increment(id, "datom");

        assertThat(updated).isEqualTo(1);
        entityManager.flush();
        assertThat(repository.findById(id).orElseThrow().getNumero()).isEqualTo(1L);
    }

    @Test
    @DisplayName("increment() updates no row when the key does not exist")
    void incrementUpdatesNoRowWhenTheKeyDoesNotExist() {
        NewContadorEntityId id = TechnicalSequenceKey.forPurchaseId().id();

        int updated = repository.increment(id, "datom");

        assertThat(updated).isZero();
    }

    @Test
    @DisplayName("findNumeroById() returns the stored number")
    void findNumeroByIdReturnsTheStoredNumber() {
        NewContadorEntityId id = TechnicalSequenceKey.forRelatedAccount().id();
        repository.save(new NewContadorEntity(id, 7L, "datom"));

        assertThat(repository.findNumeroById(id)).contains(7L);
    }

    @Test
    @DisplayName("findNumeroById() returns empty when the key does not exist")
    void findNumeroByIdReturnsEmptyWhenTheKeyDoesNotExist() {
        assertThat(repository.findNumeroById(TechnicalSequenceKey.forSalesId().id())).isEmpty();
    }
}
