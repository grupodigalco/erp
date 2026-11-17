package com.digalco.erp.purchase.note.infrastructure.erp.wingest.repository;

import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteLineEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WingestPurchaseNoteLineJpaRepository extends JpaRepository<PurchaseNoteLineEntity, Integer> {

    List<PurchaseNoteLineEntity> findByIdentificationCanAndIdentificationEjealbAndIdentificationNumalbOrderByIdentificationNumlinAsc(
            String can, Integer ejealb, Integer numalb);
}
