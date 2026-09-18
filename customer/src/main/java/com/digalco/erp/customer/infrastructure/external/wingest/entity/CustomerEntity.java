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

    // =========================================================================
    // 2. Identificación / Fiscal (12 fields)
    // =========================================================================
    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "TIPIVACLI", nullable = false, length = 1)
    private String tipivacli;

    @Column(name = "TIPIVACL2", nullable = false, precision = 1, scale = 0)
    private Integer tipivacl2;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "REGIVA", nullable = false, length = 3)
    private String regiva;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "IDTAX1", nullable = false, length = 5)
    private String idtax1;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "IDTAX2", nullable = false, length = 5)
    private String idtax2;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "IDTAX3", nullable = false, length = 5)
    private String idtax3;

    @Column(name = "TIPODNI", nullable = false, precision = 1, scale = 0)
    private Integer tipodni;

    @Column(name = "IRPFBASTOT", nullable = false, precision = 1, scale = 0)
    private Integer irpfbastot;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CODACT", nullable = false, length = 12)
    private String codact;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CODEAN", nullable = false, length = 13)
    private String codean;

    @Column(name = "REGMERC", nullable = false, length = 50)
    private String regmerc;

    @Column(name = "ACTIVIDAD", nullable = false, length = 75)
    private String actividad;

    // =========================================================================
    // 3. Tipo / Clasificación (10 fields)
    // =========================================================================
    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "TIPCLI", nullable = false, length = 5)
    private String tipcli;

    @Column(name = "TARCLI", nullable = false, precision = 2, scale = 0)
    private Integer tarcli;

    @Column(name = "ACTCOM", nullable = false)
    private boolean actcom;

    @Column(name = "GRUFAC", nullable = false)
    private boolean grufac;

    @Column(name = "ENVIADO", nullable = false)
    private boolean enviado;

    @Column(name = "ESPECIAL", nullable = false)
    private boolean especial;

    @Column(name = "BLOQUEAR", nullable = false)
    private boolean bloquear;

    @Column(name = "CLIINT", nullable = false)
    private boolean cliint;

    @Column(name = "INPARARAN", nullable = false)
    private boolean inpararan;

    @Column(name = "PUNVER", nullable = false)
    private boolean punver;

    public Integer getCodcli() { return codcli; }
    public void setCodcli(Integer codcli) { this.codcli = codcli; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public String getNomcom() { return nomcom; }
    public void setNomcom(String nomcom) { this.nomcom = nomcom; }

    public String getCif() { return cif; }
    public void setCif(String cif) { this.cif = cif; }

    public String getTipivacli() { return tipivacli; }
    public void setTipivacli(String tipivacli) { this.tipivacli = tipivacli; }

    public Integer getTipivacl2() { return tipivacl2; }
    public void setTipivacl2(Integer tipivacl2) { this.tipivacl2 = tipivacl2; }

    public String getRegiva() { return regiva; }
    public void setRegiva(String regiva) { this.regiva = regiva; }

    public String getIdtax1() { return idtax1; }
    public void setIdtax1(String idtax1) { this.idtax1 = idtax1; }

    public String getIdtax2() { return idtax2; }
    public void setIdtax2(String idtax2) { this.idtax2 = idtax2; }

    public String getIdtax3() { return idtax3; }
    public void setIdtax3(String idtax3) { this.idtax3 = idtax3; }

    public Integer getTipodni() { return tipodni; }
    public void setTipodni(Integer tipodni) { this.tipodni = tipodni; }

    public Integer getIrpfbastot() { return irpfbastot; }
    public void setIrpfbastot(Integer irpfbastot) { this.irpfbastot = irpfbastot; }

    public String getCodact() { return codact; }
    public void setCodact(String codact) { this.codact = codact; }

    public String getCodean() { return codean; }
    public void setCodean(String codean) { this.codean = codean; }

    public String getRegmerc() { return regmerc; }
    public void setRegmerc(String regmerc) { this.regmerc = regmerc; }

    public String getActividad() { return actividad; }
    public void setActividad(String actividad) { this.actividad = actividad; }

    public String getTipcli() { return tipcli; }
    public void setTipcli(String tipcli) { this.tipcli = tipcli; }

    public Integer getTarcli() { return tarcli; }
    public void setTarcli(Integer tarcli) { this.tarcli = tarcli; }

    public boolean isActcom() { return actcom; }
    public void setActcom(boolean actcom) { this.actcom = actcom; }

    public boolean isGrufac() { return grufac; }
    public void setGrufac(boolean grufac) { this.grufac = grufac; }

    public boolean isEnviado() { return enviado; }
    public void setEnviado(boolean enviado) { this.enviado = enviado; }

    public boolean isEspecial() { return especial; }
    public void setEspecial(boolean especial) { this.especial = especial; }

    public boolean isBloquear() { return bloquear; }
    public void setBloquear(boolean bloquear) { this.bloquear = bloquear; }

    public boolean isCliint() { return cliint; }
    public void setCliint(boolean cliint) { this.cliint = cliint; }

    public boolean isInpararan() { return inpararan; }
    public void setInpararan(boolean inpararan) { this.inpararan = inpararan; }

    public boolean isPunver() { return punver; }
    public void setPunver(boolean punver) { this.punver = punver; }
}
