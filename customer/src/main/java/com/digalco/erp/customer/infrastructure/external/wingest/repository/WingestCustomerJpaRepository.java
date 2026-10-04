package com.digalco.erp.customer.infrastructure.external.wingest.repository;

import com.digalco.erp.customer.infrastructure.external.wingest.entity.CustomerEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WingestCustomerJpaRepository extends JpaRepository<CustomerEntity, Integer> {
}
