package com.digalco.erp.customer.infrastructure.external.wingest.repository;

import com.digalco.erp.customer.infrastructure.external.wingest.entity.CustomerEntity;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository for the Wingest {@code clientes} table mirror
 * ({@link CustomerEntity}). The PK is the natural client code
 * ({@code codcli}, {@code Integer}); the port's {@code findByCode} contract
 * is satisfied by the inherited {@link JpaRepository#findById(Object)}
 * derived query — no custom {@code @Query} or method-name derivation
 * needed at this stage.
 *
 * <p>Lives under {@code adapter/repository/} per the ADR-005 + ADR-008
 * pattern (the shared module's postal-codes and payment-methods repos sit
 * under the same folder even though the FQN contains "repository" — see
 * ADR-008 §6.1: the folder name is a packaging detail).
 *
 * @see CustomerEntity
 * @see JpaRepository
 */
public interface WingestCustomerJpaRepository extends JpaRepository<CustomerEntity, Integer> {
}
