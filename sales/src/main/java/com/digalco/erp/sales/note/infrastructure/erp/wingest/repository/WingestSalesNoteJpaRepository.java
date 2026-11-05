package com.digalco.erp.sales.note.infrastructure.erp.wingest.repository;

import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntityId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface WingestSalesNoteJpaRepository extends JpaRepository<SalesNoteEntity, SalesNoteEntityId> {

    Optional<SalesNoteEntity> findByIdCanAndIdEjealbAndIdNumalb(String can, Integer ejealb, Integer numalb);

    // The billing columns live inside embedded groups, so the projection
    // cannot be expressed as a derived query. The projection filters by the
    // natural key of the row: the channel, the exercise and the number. The
    // billing series is an attribute of the row, not part of its identity.
    @Query("""
            select new com.digalco.erp.sales.note.infrastructure.erp.wingest.repository.SalesNoteBillingStatus(
                e.billing.numfac, e.billing.ejefac, e.totals.totfac)
            from SalesNoteEntity e
            where e.id.can = :can and e.id.ejealb = :ejealb and e.id.numalb = :numalb
            """)
    Optional<SalesNoteBillingStatus> findBillingStatusByIdCanAndIdEjealbAndIdNumalb(@Param("can") String can,
                                                                                    @Param("ejealb") Integer ejealb,
                                                                                    @Param("numalb") Integer numalb);

    // The range of the audit is a window of issue dates, not of exercises: a window that crosses
    // the year boundary is resolved by the date of the row. The issue date is a datetime, so the
    // window is half open and the caller makes the last day inclusive.
    @Query("""
            select e from SalesNoteEntity e
            where e.id.can = :can
              and e.dates.fecalb >= :from
              and e.dates.fecalb < :toExclusive
            order by e.dates.fecalb asc
            """)
    List<SalesNoteEntity> findByIssueDateRange(@Param("can") String can,
                                               @Param("from") LocalDateTime from,
                                               @Param("toExclusive") LocalDateTime toExclusive);
}
