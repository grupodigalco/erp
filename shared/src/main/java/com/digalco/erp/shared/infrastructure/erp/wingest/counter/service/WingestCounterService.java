package com.digalco.erp.shared.infrastructure.erp.wingest.counter.service;

import com.digalco.erp.shared.infrastructure.erp.wingest.counter.entity.NewContadorEntity;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.entity.NewContadorEntityId;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.repository.WingestNewContadorJpaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Transactional
public class WingestCounterService {

    private static final Logger log = LoggerFactory.getLogger(WingestCounterService.class);

    private final WingestNewContadorJpaRepository repository;

    public WingestCounterService(WingestNewContadorJpaRepository repository) {
        this.repository = repository;
    }

    // The Bridge never generates sequences and never does numero + 1:
    // Datom owns the number and Wingest only advances when the incoming
    // number is strictly greater than the one it already holds.
    //
    // The class is transactional so creating a missing row and advancing it
    // are one atomic unit: a reader never observes the intermediate 0.
    public void ensureAndAdvance(NewContadorEntityId id, long candidateNumber, String modifiedBy) {
        if (repository.findById(id).isEmpty()) {
            repository.save(new NewContadorEntity(id, 0L, modifiedBy));
            log.debug("Wingest counter row created for {}", id);
        }
        int updated = repository.advanceIfGreater(id, candidateNumber, modifiedBy);
        log.debug("Wingest counter {} advance attempt for candidate {} ({} rows updated)",
                id, candidateNumber, updated);
    }

    public void advanceSalesNote(int eje, long candidateNumber, String user) {
        ensureAndAdvance(NewContadorEntityId.forSalesNote(eje), candidateNumber, user);
    }

    public void advancePurchaseNote(int eje, long candidateNumber, String user) {
        ensureAndAdvance(NewContadorEntityId.forPurchaseNote(eje), candidateNumber, user);
    }

    public void advanceCustomer(long candidateNumber, String user) {
        ensureAndAdvance(NewContadorEntityId.forCustomer(), candidateNumber, user);
    }

    public void advanceProvider(long candidateNumber, String user) {
        ensureAndAdvance(NewContadorEntityId.forProvider(), candidateNumber, user);
    }
}
