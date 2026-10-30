package com.digalco.erp.sales.note.infrastructure.erp.wingest.repository;

import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface WingestSalesNoteLineJpaRepository extends JpaRepository<SalesNoteLineEntity, Integer> {

    List<SalesNoteLineEntity> findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
            String can, Integer ejealb, Integer numalb);

    // The note header owns no cascade, so a rectified note drops its lines
    // with an explicit bulk delete. It needs an active transaction: the
    // gateway opens it, not the repository.
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            delete from SalesNoteLineEntity l
            where l.identification.can = :can
              and l.identification.ejealb = :ejealb
              and l.identification.numalb = :numalb
            """)
    int deleteByCanAndEjealbAndNumalb(@Param("can") String can,
                                       @Param("ejealb") Integer ejealb,
                                       @Param("numalb") Integer numalb);
}
