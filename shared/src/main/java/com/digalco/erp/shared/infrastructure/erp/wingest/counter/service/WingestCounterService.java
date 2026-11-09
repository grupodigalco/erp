package com.digalco.erp.shared.infrastructure.erp.wingest.counter.service;

import com.digalco.erp.shared.infrastructure.erp.wingest.counter.entity.NewContadorEntity;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.entity.NewContadorEntityId;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.key.DomainCounterKey;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.key.TechnicalSequenceKey;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.repository.WingestNewContadorJpaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

// Two counter families live in the same Wingest table:
//
//   - Datom-owned counters (NUMALBCLI, NUMALBPRO, CODCLI, CODPRO): Datom owns
//     the number, so the bridge never generates it — Wingest only advances the
//     counter when the incoming number is strictly greater than the one it
//     already holds.
//   - Wingest-internal technical sequences (IDVENTA, IDCOMPRA, IDENVLIN,
//     ACUENREL, IDLINEA): nobody sends the number, so the bridge allocates it by
//     incrementing the stored value atomically.
//
// The two families are separate types (DomainCounterKey and TechnicalSequenceKey),
// so a key of one family cannot be passed to a method of the other: the mix-up is
// a compile error, not a runtime surprise.
@Component
@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")
@Transactional
public class WingestCounterService {

    private static final Logger log = LoggerFactory.getLogger(WingestCounterService.class);

    private final WingestNewContadorJpaRepository repository;

    public WingestCounterService(WingestNewContadorJpaRepository repository) {
        this.repository = repository;
    }

    // Datom owns the number of a Datom-owned counter: the bridge never
    // generates it and never does numero + 1 — Wingest only advances when the
    // incoming number is strictly greater than the one it already holds.
    //
    // The class is transactional so creating a missing row and advancing it
    // are one atomic unit: a reader never observes the intermediate 0.
    public void ensureAndAdvance(DomainCounterKey key, long candidateNumber, String modifiedBy) {
        NewContadorEntityId id = key.id();
        if (repository.findById(id).isEmpty()) {
            repository.save(new NewContadorEntity(id, 0L, modifiedBy));
            log.debug("Wingest counter row created for {}", id);
        }
        int updated = repository.advanceIfGreater(id, candidateNumber, modifiedBy);
        log.debug("Wingest counter {} advance attempt for candidate {} ({} rows updated)",
                id, candidateNumber, updated);
    }

    // Allocates the next value of a Wingest-internal technical sequence.
    // The row is created at 0 when it does not exist yet, then incremented by
    // one in a single atomic UPDATE — the caller receives the stored value.
    public long nextValue(TechnicalSequenceKey key, String modifiedBy) {
        NewContadorEntityId id = key.id();
        if (repository.findById(id).isEmpty()) {
            repository.save(new NewContadorEntity(id, 0L, modifiedBy));
            log.debug("Wingest counter row created for {}", id);
        }
        int updated = repository.increment(id, modifiedBy);
        if (updated == 0) {
            throw new IllegalStateException(
                    "Wingest counter row for " + id + " vanished before the increment");
        }
        long numero = repository.findNumeroById(id).orElseThrow(() -> new IllegalStateException(
                "Wingest counter number for " + id + " is missing after the increment"));
        log.debug("Wingest counter {} allocated {}", id, numero);
        return numero;
    }

    // Reserves a whole block of identifiers in a single atomic UPDATE: the
    // stored number is bumped by the size of the block, and the reserved
    // identifiers are the consecutive values the counter ends holding.
    // A non-positive size reserves nothing and does not touch the database.
    public List<Long> nextLineIds(TechnicalSequenceKey key, int count, String modifiedBy) {
        if (count <= 0) {
            return List.of();
        }
        NewContadorEntityId id = key.id();
        if (repository.findById(id).isEmpty()) {
            repository.save(new NewContadorEntity(id, 0L, modifiedBy));
            log.debug("Wingest counter row created for {}", id);
        }
        int updated = repository.incrementBy(id, count, modifiedBy);
        if (updated == 0) {
            throw new IllegalStateException(
                    "Wingest counter row for " + id + " vanished before the increment");
        }
        long last = repository.findNumeroById(id).orElseThrow(() -> new IllegalStateException(
                "Wingest counter number for " + id + " is missing after the increment"));
        List<Long> reserved = new ArrayList<>(count);
        for (long value = last - count + 1; value <= last; value++) {
            reserved.add(value);
        }
        log.debug("Wingest counter {} reserved the block {}", id, reserved);
        return reserved;
    }
}
