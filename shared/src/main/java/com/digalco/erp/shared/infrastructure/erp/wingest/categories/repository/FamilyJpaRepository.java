package com.digalco.erp.shared.infrastructure.erp.wingest.categories.repository;

import com.digalco.erp.shared.infrastructure.erp.wingest.categories.entity.FamilyEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface FamilyJpaRepository extends JpaRepository<FamilyEntity, String> {

    // Containing (not ContainingIgnoreCase): DESADI is a real text column and
    // upper(text) fails on SQL Server (Msg 8116), while text LIKE ? works and
    // is case-insensitive under the default CI collation.
    Optional<FamilyEntity> findFirstByDesadiContainingOrderByCodfamAsc(String desadi);
}
