package com.digalco.erp.customer.infrastructure.erp.wingest.repository;

import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WingestCustomerJpaRepository extends JpaRepository<CustomerEntity, Integer> {
}
