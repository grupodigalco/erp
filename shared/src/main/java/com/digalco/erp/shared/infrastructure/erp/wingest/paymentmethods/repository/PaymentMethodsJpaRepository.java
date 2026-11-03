package com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.repository;

import com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.entity.PaymentMethodsEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface PaymentMethodsJpaRepository extends JpaRepository<PaymentMethodsEntity, String> {

    // The Wingest catalogue stores DES as a fixed-width char(N) column, so the
    // stored description carries the padding of the dump. The comparison trims
    // both sides, so the same description is found on SQL Server (which ignores
    // the trailing spaces) and on H2 (which does not). The rows come back
    // ordered by code so the first match is deterministic.
    @Query("""
            SELECT f FROM PaymentMethodsEntity f
            WHERE UPPER(TRIM(f.des)) = UPPER(TRIM(:description))
            ORDER BY f.forpag
            """)
    List<PaymentMethodsEntity> findAllByTrimmedDesIgnoreCase(@Param("description") String description);
}
