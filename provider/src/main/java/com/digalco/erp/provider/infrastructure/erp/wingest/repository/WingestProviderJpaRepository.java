package com.digalco.erp.provider.infrastructure.erp.wingest.repository;

import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WingestProviderJpaRepository extends JpaRepository<ProviderEntity, Integer> {
}
