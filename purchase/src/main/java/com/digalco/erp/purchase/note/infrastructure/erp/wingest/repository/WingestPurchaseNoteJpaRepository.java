package com.digalco.erp.purchase.note.infrastructure.erp.wingest.repository;

import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteEntity;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteEntityId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface WingestPurchaseNoteJpaRepository extends JpaRepository<PurchaseNoteEntity, PurchaseNoteEntityId> {

    Optional<PurchaseNoteEntity> findByIdCanAndIdEjealbAndIdNumalb(String can, Integer ejealb, Integer numalb);

    // The billing columns live inside embedded groups, so the projection
    // cannot be expressed as a derived query. The projection filters by the
    // natural key of the row: the channel, the exercise and the number.
    @Query("""
            select new com.digalco.erp.purchase.note.infrastructure.erp.wingest.repository.PurchaseNoteBillingStatus(
                e.billing.numfac, e.billing.ejefac, e.totals.totfac)
            from PurchaseNoteEntity e
            where e.id.can = :can and e.id.ejealb = :ejealb and e.id.numalb = :numalb
            """)
    Optional<PurchaseNoteBillingStatus> findBillingStatusByIdCanAndIdEjealbAndIdNumalb(@Param("can") String can,
                                                                                         @Param("ejealb") Integer ejealb,
                                                                                         @Param("numalb") Integer numalb);

    // The natural keys of the notes the ERP holds inside a window of issue dates. The projection
    // reads only the columns of the key and no lines: the detection of the unexpected notes does
    // not need anything else, and the physical columns of the ERP never leave the adapter.
    // The window is half open, so the last day of the range is reached complete.
    @Query("""
            select new com.digalco.erp.purchase.note.infrastructure.erp.wingest.repository.PurchaseNoteDocumentKeyRow(
                e.id.ejealb, e.id.numalb)
            from PurchaseNoteEntity e
            where e.id.can = :can
              and e.dates.fecalb >= :from
              and e.dates.fecalb < :toExclusive
            order by e.dates.fecalb asc
            """)
    List<PurchaseNoteDocumentKeyRow> findByIssueDateRange(@Param("can") String can,
                                                          @Param("from") LocalDateTime from,
                                                          @Param("toExclusive") LocalDateTime toExclusive);
}
