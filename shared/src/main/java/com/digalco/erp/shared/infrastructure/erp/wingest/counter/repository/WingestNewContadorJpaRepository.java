package com.digalco.erp.shared.infrastructure.erp.wingest.counter.repository;

import com.digalco.erp.shared.infrastructure.erp.wingest.counter.entity.NewContadorEntity;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.entity.NewContadorEntityId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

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

    // Atomic increment for the sequences Wingest assigns internally
    // (IDVENTA, IDCOMPRA, IDENVLIN, ACUENREL): the stored number is bumped by
    // one in a single UPDATE, so concurrent allocators never share a value.
    @Transactional
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE NewContadorEntity c
            SET c.numero = c.numero + 1, c.modificadoPor = :modifiedBy
            WHERE c.id = :id
            """)
    int increment(
            @Param("id") NewContadorEntityId id,
            @Param("modifiedBy") String modifiedBy
    );

    // Atomic batch increment for the sequences that reserve a block of
    // identifiers at once (IDLINEA): the stored number is bumped by the size of
    // the block in a single UPDATE, so the whole block belongs to the caller.
    @Transactional
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE NewContadorEntity c
            SET c.numero = c.numero + :count, c.modificadoPor = :modifiedBy
            WHERE c.id = :id
            """)
    int incrementBy(
            @Param("id") NewContadorEntityId id,
            @Param("count") int count,
            @Param("modifiedBy") String modifiedBy
    );

    // Reads the stored number straight from the column, without materialising
    // the entity.
    @Transactional(readOnly = true)
    @Query("SELECT c.numero FROM NewContadorEntity c WHERE c.id = :id")
    Optional<Long> findNumeroById(@Param("id") NewContadorEntityId id);
}
