package com.digalco.erp.customer.infrastructure.external.wingest.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * JPA mirror of the Wingest SQL Server {@code clientes} table.
 * Lives in {@code infrastructure/external/wingest/entity/} per ADR-004 §2.2
 * + §2.6 (the entity is adapter-specific because its column names mirror
 * the Wingest DDL verbatim).
 *
 * <h2>Composition</h2>
 *
 * The entity is a thin aggregator that holds only the natural identifier
 * ({@code codcli}) plus six {@code @Embedded} field groups:
 * <ul>
 *   <li>{@link CustomerEntityIdentification} — identification columns.</li>
 *   <li>{@link CustomerEntityCommercial}      — commercial / non-payment columns.</li>
 *   <li>{@link CustomerEntityPaymentMethod}  — payment-method code + day columns.</li>
 *   <li>{@link CustomerEntityContact}         — contact columns.</li>
 *   <li>{@link CustomerEntityAddress}        — address columns (incl. composite USUPROP).</li>
 *   <li>{@link CustomerEntityOthersFields}    — every remaining loose column
 *       (regions 2, 3, 5–17, 18–25 minus the embedded slices).</li>
 * </ul>
 *
 * <p>All getters/setters live on the respective embeddables. Hibernate
 * resolves the DDL mapping via field reflection on the embeddable's
 * class (where the {@code @Column} annotations actually sit); this entity
 * only carries the natural identifier and the six field groups.
 *
 * <h2>Annotation conventions</h2>
 *
 * <ul>
 *   <li>{@code @Id} only on {@code codcli} (REQ-CE-002). No
 *       {@code @GeneratedValue} — Datom supplies the natural client code.</li>
 *   <li>{@code @Convert(TrimmedStringConverter.class)} on every
 *       {@code char(N)} column (REQ-CE-006); varchar columns MUST NOT
 *       carry {@code @Convert}.</li>
 *   <li>Datetime defaults (5 audit fields → now; 3 sentinels → 1900-01-01)
 *       are initialised in the
 *       {@link CustomerEntityOthersFields} constructor — Hibernate requires
 *       a no-arg constructor on the entity (still provided here).</li>
 * </ul>
 *
 * <h2>Excluded columns (3)</h2>
 *
 * The following DDL columns are NOT mapped to Java fields and MUST NOT
 * appear in generated INSERT/UPDATE SQL: {@code IDRECNO},
 * {@code UTS}, {@code CODTIP}.
 */
@Entity
@Table(name = "clientes")
public class CustomerEntity {

    public CustomerEntity() {
        // Hibernate requires a no-arg constructor.
        // Datetime defaults live in CustomerEntityOthersFields.
    }

    // =========================================================================
    // 1. Identificación / PK (1 field)
    // =========================================================================
    @Id
    @Column(name = "CODCLI", nullable = false, precision = 7, scale = 0)
    private Integer codcli;

    @Embedded
    private CustomerEntityIdentification identification = new CustomerEntityIdentification();

    @Embedded
    private CustomerEntityCommercial commercial = new CustomerEntityCommercial();

    @Embedded
    private CustomerEntityPaymentMethod paymentMethod = new CustomerEntityPaymentMethod();

    @Embedded
    private CustomerEntityContact contact = new CustomerEntityContact();

    @Embedded
    private CustomerEntityAddress address = new CustomerEntityAddress();

    @Embedded
    private CustomerEntityOthersFields othersFields = new CustomerEntityOthersFields();

    public Integer getCodcli() { return codcli; }
    public void setCodcli(Integer codcli) { this.codcli = codcli; }

    public CustomerEntityIdentification getIdentification() { return identification; }
    public void setIdentification(CustomerEntityIdentification identification) { this.identification = identification; }

    public CustomerEntityCommercial getCommercial() { return commercial; }
    public void setCommercial(CustomerEntityCommercial commercial) { this.commercial = commercial; }

    public CustomerEntityPaymentMethod getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(CustomerEntityPaymentMethod paymentMethod) { this.paymentMethod = paymentMethod; }

    public CustomerEntityContact getContact() { return contact; }
    public void setContact(CustomerEntityContact contact) { this.contact = contact; }

    public CustomerEntityAddress getAddress() { return address; }
    public void setAddress(CustomerEntityAddress address) { this.address = address; }

    public CustomerEntityOthersFields getOthersFields() { return othersFields; }
    public void setOthersFields(CustomerEntityOthersFields othersFields) { this.othersFields = othersFields; }
}