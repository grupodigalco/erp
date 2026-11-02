package com.digalco.erp.sales.note.infrastructure.erp.wingest.repository;

import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WingestSalesNoteLineJpaRepository extends JpaRepository<SalesNoteLineEntity, Integer> {

    List<SalesNoteLineEntity> findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
            String can, Integer ejealb, Integer numalb);
}
