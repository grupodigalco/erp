package com.digalco.erp.customer.infrastructure.external.wingest.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * JPA mirror of the Wingest SQL Server {@code clientes} table (163 mapped columns,
 * 25 regions). Lives in {@code infrastructure/external/wingest/entity/} per ADR-004
 * §2.2 + §2.6.
 *
 * <p>Annotation conventions, excluded columns, and date semantics are documented
 * once the entity has fields (after TASK-003). The full javadoc will land in
 * TASK-022 along with the {@code package-info.java}.
 */
@Entity
@Table(name = "clientes")
public class CustomerEntity {

    public CustomerEntity() {
        // Hibernate requires a no-arg constructor.
        // Datetime defaults (interpretation B per engram #507) are added in TASK-012 + TASK-016.
    }
}