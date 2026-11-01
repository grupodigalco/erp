package com.digalco.erp.sales.note.infrastructure.erp.wingest.repository;

import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntityId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface WingestSalesNoteJpaRepository extends JpaRepository<SalesNoteEntity, SalesNoteEntityId> {

    Optional<SalesNoteEntity> findByIdCanAndIdEjealbAndIdNumalb(String can, Integer ejealb, Integer numalb);

    // The billing columns live inside embedded groups, so the projection
    // cannot be expressed as a derived query.
    @Query("""
            select new com.digalco.erp.sales.note.infrastructure.erp.wingest.repository.SalesNoteBillingStatus(
                e.billing.numfac, e.billing.ejefac, e.totals.totfac)
            from SalesNoteEntity e
            where e.id.can = :can and e.id.ejealb = :ejealb and e.id.numalb = :numalb
            """)
    Optional<SalesNoteBillingStatus> findBillingStatusByIdCanAndIdEjealbAndIdNumalb(@Param("can") String can,
                                                                                    @Param("ejealb") Integer ejealb,
                                                                                    @Param("numalb") Integer numalb);

    // The natural key of a note is exercise + series + number, so the projection
    // filters by the series too.
    @Query("""
            select new com.digalco.erp.sales.note.infrastructure.erp.wingest.repository.SalesNoteBillingStatus(
                e.billing.numfac, e.billing.ejefac, e.totals.totfac)
            from SalesNoteEntity e
            where e.id.can = :can and e.id.ejealb = :ejealb and e.id.numalb = :numalb
              and e.identification.serfac = :serfac
            """)
    Optional<SalesNoteBillingStatus> findBillingStatusByIdCanAndIdEjealbAndIdNumalbAndIdentificationSerfac(
            @Param("can") String can,
            @Param("ejealb") Integer ejealb,
            @Param("numalb") Integer numalb,
            @Param("serfac") Integer serfac);
}
