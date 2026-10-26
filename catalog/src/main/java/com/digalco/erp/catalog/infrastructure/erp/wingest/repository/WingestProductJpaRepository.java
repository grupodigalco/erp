package com.digalco.erp.catalog.infrastructure.erp.wingest.repository;

import com.digalco.erp.catalog.infrastructure.erp.wingest.entity.ProductEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WingestProductJpaRepository extends JpaRepository<ProductEntity, String> {
}
