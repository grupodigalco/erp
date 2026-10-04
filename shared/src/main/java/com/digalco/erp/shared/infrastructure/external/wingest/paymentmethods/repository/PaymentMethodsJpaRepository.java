package com.digalco.erp.shared.infrastructure.external.wingest.paymentmethods.repository;

import com.digalco.erp.shared.infrastructure.external.wingest.paymentmethods.entity.PaymentMethodsEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PaymentMethodsJpaRepository extends JpaRepository<PaymentMethodsEntity, String> {

    Optional<PaymentMethodsEntity> findFirstByDesIgnoreCase(String des);
}