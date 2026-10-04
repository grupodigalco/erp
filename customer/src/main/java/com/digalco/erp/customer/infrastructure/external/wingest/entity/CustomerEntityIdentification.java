package com.digalco.erp.customer.infrastructure.external.wingest.entity;

import com.digalco.erp.customer.infrastructure.external.wingest.converter.TrimmedStringConverter;
import com.digalco.erp.shared.domain.valueobjects.IdentificationType;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;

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
        this.nom = "";
        this.nomcom = "";
        this.cif = "";
        this.tipodni = 1;          // DDL: TIPODNI numeric(1,0) DEFAULT 1
        this.regiva = "";
        this.tanirpf = BigDecimal.ZERO;
        // tipivacl2 = 1 is the SPAIN default fallback the bridge uses
        // when residenceType is null.
        this.tipivacl2 = 1;
        // tipivacli = "M" is the default fallback when vatRegime is null
        // or its code is not classified.
        this.tipivacli = "M";
        // codter = "" is the default fallback when groupCode is null.
        this.codter = "";
        // esvies is always written from identificationType (true iff NIF_IVA).
        this.esvies = false;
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
