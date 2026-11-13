package com.digalco.erp.shared.infrastructure.erp.wingest.counter.service;

import com.digalco.erp.shared.infrastructure.erp.wingest.SharedJpaTestConfiguration;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.entity.NewContadorEntity;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.entity.NewContadorEntityId;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.key.TechnicalSequenceKey;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.repository.WingestNewContadorJpaRepository;
import com.digalco.erp.testsupport.mssql.AbstractMssqlIT;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@EntityScan(basePackages = "com.digalco.erp.shared.infrastructure.erp.wingest.counter.entity")
@EnableJpaRepositories(basePackages = "com.digalco.erp.shared.infrastructure.erp.wingest.counter.repository")
@Import({SharedJpaTestConfiguration.class, WingestCounterService.class})
// The test transaction is disabled on purpose: the counter row has to be COMMITTED before the
// worker threads start, otherwise the threads would not see it and the test would exercise the
// "two concurrent inserts" race instead of the atomic increment path (ADR-026 §2.5).
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@DisplayName("WingestCounterService (atomic allocation under concurrency)")
class WingestCounterConcurrencyIT extends AbstractMssqlIT {

    private static final int THREADS = 8;

    @Autowired
    private WingestCounterService service;

    @Autowired
    private WingestNewContadorJpaRepository repository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void removeTheCounterRow() {
        // The row is committed (no test transaction to roll it back), so it is deleted explicitly
        // to leave the shared module database exactly as it was found.
        jdbcTemplate.update(
                "DELETE FROM newcontador WHERE CAN = ? AND EJE = ? AND ELEMENTO = ?",
                "ZZ", 99, "IDVENTA");
    }

    @Test
    @Timeout(value = 60, unit = TimeUnit.SECONDS)
    @DisplayName("concurrent allocations from the same technical sequence key never share a value")
    void concurrentAllocationsFromTheSameKeyNeverShareAValue() throws Exception {
        NewContadorEntityId id = TechnicalSequenceKey.forSalesId().id();
        repository.save(new NewContadorEntity(id, 0L, "datom"));

        List<Long> allocated = allocateConcurrently(THREADS);

        assertThat(allocated)
                .as("every worker thread must return exactly one allocated value")
                .hasSize(THREADS);
        assertThat(allocated.stream().distinct())
                .as("two concurrent allocations from the same key must never share a value")
                .hasSize(THREADS);
        // The ORDER in which the threads win the row lock is not deterministic, so the invariant is
        // asserted on the SET of allocated values, never on their order. The set itself is
        // deterministic: the atomic increment hands out the consecutive block 1..N.
        assertThat(allocated.stream().sorted().toList())
                .as("the allocations must form the consecutive block 1..N")
                .containsExactlyElementsOf(consecutiveFrom(1L, THREADS));
        assertThat(repository.findNumeroById(id))
                .as("the counter row must end holding the last allocated value")
                .contains((long) THREADS);
    }

    private List<Long> allocateConcurrently(int threads) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch finished = new CountDownLatch(threads);
        List<Future<Long>> futures = new ArrayList<>();
        try {
            for (int i = 0; i < threads; i++) {
                futures.add(executor.submit(() -> {
                    try {
                        // Every thread waits on the same latch, so all of them hit the counter
                        // within the same window instead of running one after the other.
                        start.await();
                        return service.nextValue(TechnicalSequenceKey.forSalesId(), "datom");
                    } finally {
                        finished.countDown();
                    }
                }));
            }
            start.countDown();
            assertThat(finished.await(30, TimeUnit.SECONDS))
                    .as("every worker thread must finish within the timeout")
                    .isTrue();
            List<Long> allocated = new ArrayList<>();
            for (Future<Long> future : futures) {
                allocated.add(future.get(10, TimeUnit.SECONDS));
            }
            return allocated;
        } finally {
            // A hung thread must never keep the build waiting: the pool is interrupted and the
            // JVM is released even if an assertion above failed.
            executor.shutdownNow();
            assertThat(executor.awaitTermination(10, TimeUnit.SECONDS))
                    .as("the worker threads must be released")
                    .isTrue();
        }
    }

    private static List<Long> consecutiveFrom(long first, int count) {
        List<Long> values = new ArrayList<>(count);
        for (long value = first; value < first + count; value++) {
            values.add(value);
        }
        return values;
    }
}
