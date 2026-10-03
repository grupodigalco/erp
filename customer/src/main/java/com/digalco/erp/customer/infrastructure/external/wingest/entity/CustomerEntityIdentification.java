package com.digalco.erp.customer.infrastructure.external.wingest.entity;

import com.digalco.erp.customer.infrastructure.external.wingest.converter.TrimmedStringConverter;
import com.digalco.erp.shared.domain.valueobjects.IdentificationType;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;

/**
 * @Embeddable that groups the columns of {@link CustomerEntity} which are
 * populated from the domain {@code CustomerIdentification} VO, EXCLUDING the
 * primary key ({@code codcli}).
 *
 * <h2>Why {@code codcli} stays on the owning entity (Opción X)</h2>
 *
 * The entity's natural primary key is {@code CODCLI} (the Datom-assigned
 * client code). Per the Opción X decision, {@code @Id} remains directly on
 * {@link CustomerEntity}; this embeddable carries only the six non-PK columns
 * that conceptually belong to the customer's identification. Keeping the
 * {@code @Id} on the owning entity is the canonical Hibernate / JPA pattern,
 * avoids metamodel edge cases and keeps Spring Data
 * {@code JpaRepository<CustomerEntity, Integer>} working out of the box.
 *
 * <h2>Field mapping (domain → entity)</h2>
 *
 * <ul>
 *   <li>{@code legalName} → {@code nom}</li>
 *   <li>{@code tradeName} → {@code nomcom}</li>
 *   <li>{@code vatNumber} → {@code cif} (composition rule lives in the mapper)</li>
 *   <li>{@code identificationType} → {@code tipodni} (ordinal)</li>
 *   <li>{@code vatRegime} → {@code regiva}</li>
 *   <li>{@code withholdings} → {@code tanirpf}</li>
 *   <li>{@code residenceType} → {@code tipivacl2} (códigos Wingest 1..4;
 *       switch privado en {@code CustomerEntityMapper.resolveTipivacl2})</li>
 *   <li>{@code vatRegime} → {@code tipivacli} (letra Wingest M / D / E;
 *       switch privado en {@code CustomerEntityMapper.resolveTipivacli})</li>
 *   <li>{@code groupCode} → {@code codter} (varchar(12) NOT NULL; helper
 *       privado en {@code CustomerEntityMapper.resolveCodter} — null
 *       groupCode → {@code ""}, positive int → {@code String.valueOf(int)})</li>
 *   <li>{@code identificationType} → {@code esvies} (boolean NOT NULL;
 *       true iff {@link IdentificationType#NIF_IVA} — VIES / intracomunitary
 *       VAT validation. Inverse mapping not required: {@code identificationType}
 *       is already reconstructed from {@code tipodni} in toDomain).</li>
 * </ul>
 *
 * <h2>DDL parity</h2>
 *
 * Each field carries the same {@code @Column} declaration that the entity
 * had before the split — the column name, nullability and length/precision
 * are preserved verbatim so the schema mapping is bit-identical. Hibernate
 * flattens this embeddable into the parent's table ({@code clientes}) on
 * INSERT, UPDATE and SELECT.
 */
@Embeddable
public class CustomerEntityIdentification {

    @Column(name = "NOM", nullable = false, length = 120)
    private String nom;

    @Column(name = "NOMCOM", nullable = false, length = 50)
    private String nomcom;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CIF", nullable = false, length = 20)
    private String cif;

    @Column(name = "TIPODNI", nullable = false, precision = 1, scale = 0)
    private Integer tipodni;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "REGIVA", nullable = false, length = 3)
    private String regiva;

    @Column(name = "TANIRPF", nullable = false, precision = 5, scale = 2)
    private BigDecimal tanirpf;

    @Column(name = "TIPIVACL2", nullable = false, precision = 1, scale = 0)
    private Integer tipivacl2;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "TIPIVACLI", nullable = false, length = 1)
    private String tipivacli;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CODTER", nullable = false, length = 12)
    private String codter;

    @Column(name = "ESVIES", nullable = false)
    private boolean esvies;

    public CustomerEntityIdentification() {
        // DDL defaults (Modern_Spanish_CI_AI / CI_AS, NOT NULL on every column).
        this.nom = "";
        this.nomcom = "";
        this.cif = "";
        this.tipodni = 1;          // DDL: TIPODNI numeric(1,0) DEFAULT 1
        this.regiva = "";
        this.tanirpf = BigDecimal.ZERO;
        this.tipivacl2 = 1;        // DDL: TIPIVACL2 numeric(1,0) DEFAULT 0
                                   // but the bridge must always set it from
                                   // residenceType, and 1 (SPAIN) is the
                                   // default fallback used by the mapper
                                   // when residenceType is null.
        this.tipivacli = "M";      // DDL: TIPIVACLI char(1) NOT NULL (no default
                                   // declared in the DDL); the bridge always
                                   // writes it from vatRegime via
                                   // resolveTipivacli and "M" is the default
                                   // fallback used when vatRegime is null or
                                   // its code is not classified.
        this.codter = "";        // DDL: CODTER varchar(12) NOT NULL (no default
                                   // declared in the DDL); the bridge always
                                   // writes it from groupCode via
                                   // resolveCodter — null groupCode → "",
                                   // positive int → String.valueOf(int).
        this.esvies = false;     // DDL: ESVIES bit NOT NULL (no default declared);
                                   // the bridge always writes it from
                                   // identificationType (true iff NIF_IVA).
    }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public String getNomcom() { return nomcom; }
    public void setNomcom(String nomcom) { this.nomcom = nomcom; }

    public String getCif() { return cif; }
    public void setCif(String cif) { this.cif = cif; }

    public Integer getTipodni() { return tipodni; }
    public void setTipodni(Integer tipodni) { this.tipodni = tipodni; }

    public String getRegiva() { return regiva; }
    public void setRegiva(String regiva) { this.regiva = regiva; }

    public BigDecimal getTanirpf() { return tanirpf; }
    public void setTanirpf(BigDecimal tanirpf) { this.tanirpf = tanirpf; }

    public Integer getTipivacl2() { return tipivacl2; }
    public void setTipivacl2(Integer tipivacl2) { this.tipivacl2 = tipivacl2; }

    public String getTipivacli() { return tipivacli; }
    public void setTipivacli(String tipivacli) { this.tipivacli = tipivacli; }

    public String getCodter() { return codter; }
    public void setCodter(String codter) { this.codter = codter; }

    public boolean getEsvies() { return esvies; }
    public void setEsvies(boolean esvies) { this.esvies = esvies; }
}
