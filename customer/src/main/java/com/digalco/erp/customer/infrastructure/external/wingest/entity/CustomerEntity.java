package com.digalco.erp.customer.infrastructure.external.wingest.entity;

import com.digalco.erp.customer.infrastructure.external.wingest.converter.TrimmedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * JPA mirror of the Wingest SQL Server {@code clientes} table (163 mapped columns,
 * 25 regions). Lives in {@code infrastructure/external/wingest/entity/} per ADR-004
 * §2.2 + §2.6.
 *
 * <h2>Annotation conventions</h2>
 * <ul>
 *   <li>{@code @Id} only on {@code codcli} (REQ-CE-002). No {@code @GeneratedValue}.</li>
 *   <li>{@code @Convert(TrimmedStringConverter.class)} on every {@code char(N)} field
 *       (REQ-CE-006).</li>
 * </ul>
 *
 * <h2>Excluded columns</h2>
 * {@code IDRECNO} (internal surrogate), {@code UTS} (rowversion),
 * {@code CODTIP} (always 'CLI') — NOT mapped.
 */
@Entity
@Table(name = "clientes")
public class CustomerEntity {

    public CustomerEntity() {
        // Hibernate requires a no-arg constructor.
        // Datetime defaults (interpretation B per engram #507) are added in TASK-012 + TASK-016.
    }

    // =========================================================================
    // 1. Identificación / PK (4 fields)
    // =========================================================================
    @Id
    @Column(name = "CODCLI", nullable = false, precision = 7, scale = 0)
    private Integer codcli;

    @Column(name = "NOM", nullable = false, length = 120)
    private String nom;

    @Column(name = "NOMCOM", nullable = false, length = 50)
    private String nomcom;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CIF", nullable = false, length = 20)
    private String cif;

    public Integer getCodcli() { return codcli; }
    public void setCodcli(Integer codcli) { this.codcli = codcli; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public String getNomcom() { return nomcom; }
    public void setNomcom(String nomcom) { this.nomcom = nomcom; }

    public String getCif() { return cif; }
    public void setCif(String cif) { this.cif = cif; }
}
