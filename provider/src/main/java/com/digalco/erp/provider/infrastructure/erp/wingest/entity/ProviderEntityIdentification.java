package com.digalco.erp.provider.infrastructure.erp.wingest.entity;

import jakarta.persistence.Embeddable;

import java.math.BigDecimal;

@Embeddable
public class ProviderEntityIdentification {

    public ProviderEntityIdentification() {
        this.nom = "";
        this.cif = "";
        this.tipodni = 1;             // DDL: TIPODNI numeric(1,0) DEFAULT 1
        this.tipivacl2 = 0;            // DDL: TIPIVACL2 numeric(1,0) DEFAULT 0
        this.tipiva = "";
        this.regiva = "";
        this.tanirpf = BigDecimal.ZERO;
        this.tangasfin = BigDecimal.ZERO;
        // Project rule: IRPFBASTOT and GFINBASTOT are always 1 even though
        // the DDL DEFAULT is 0; the bridge always writes the project rule.
        this.irpfbastot = 1;
        this.gfinbastot = 1;
        this.codter = "";
    }

    private String nom;
    private String cif;
    private Integer tipodni;
    private Integer tipivacl2;
    private String tipiva;
    private String regiva;
    private BigDecimal tanirpf;
    private BigDecimal tangasfin;
    private Integer irpfbastot;
    private Integer gfinbastot;
    private String codter;

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public String getCif() { return cif; }
    public void setCif(String cif) { this.cif = cif; }

    public Integer getTipodni() { return tipodni; }
    public void setTipodni(Integer tipodni) { this.tipodni = tipodni; }

    public Integer getTipivacl2() { return tipivacl2; }
    public void setTipivacl2(Integer tipivacl2) { this.tipivacl2 = tipivacl2; }

    public String getTipiva() { return tipiva; }
    public void setTipiva(String tipiva) { this.tipiva = tipiva; }

    public String getRegiva() { return regiva; }
    public void setRegiva(String regiva) { this.regiva = regiva; }

    public BigDecimal getTanirpf() { return tanirpf; }
    public void setTanirpf(BigDecimal tanirpf) { this.tanirpf = tanirpf; }

    public BigDecimal getTangasfin() { return tangasfin; }
    public void setTangasfin(BigDecimal tangasfin) { this.tangasfin = tangasfin; }

    public Integer getIrpfbastot() { return irpfbastot; }
    public void setIrpfbastot(Integer irpfbastot) { this.irpfbastot = irpfbastot; }

    public Integer getGfinbastot() { return gfinbastot; }
    public void setGfinbastot(Integer gfinbastot) { this.gfinbastot = gfinbastot; }

    public String getCodter() { return codter; }
    public void setCodter(String codter) { this.codter = codter; }
}
