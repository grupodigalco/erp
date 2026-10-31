package com.digalco.erp.shared.infrastructure.erp.wingest.counter.repository;

import com.digalco.erp.shared.infrastructure.erp.wingest.counter.entity.NewContadorEntity;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.entity.NewContadorEntityId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface WingestNewContadorJpaRepository extends JpaRepository<NewContadorEntity, NewContadorEntityId> {

    // Atomic conditional advance: the row is updated only when the stored
    // number is strictly lower than the candidate number. Requires an active
    // transaction — the bulk UPDATE runs inside the caller's transaction.
    @Transactional
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE NewContadorEntity c
            SET c.numero = :candidateNumber, c.modificadoPor = :modifiedBy
            WHERE c.id = :id
              AND c.numero < :candidateNumber
            """)
    int advanceIfGreater(
            @Param("id") NewContadorEntityId id,
            @Param("candidateNumber") long candidateNumber,
            @Param("modifiedBy") String modifiedBy
    );
}
