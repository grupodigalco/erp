package com.digalco.erp.provider.infrastructure.erp.wingest.entity;

import com.digalco.erp.provider.infrastructure.erp.wingest.converter.TrimmedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;

@Embeddable
public class ProviderEntityIdentification {

    public ProviderEntityIdentification() {
        this.nom = "";
        this.cif = "";
        this.tipodni = 1;             // DDL: TIPODNI numeric(1,0) DEFAULT 1
        // tipivacl2 = 1 is the SPAIN default fallback the bridge uses
        // when residenceType is null. Valid residence codes are 1..4,
        // so 0 (the DDL placeholder) is never written to the ERP.
        this.tipivacl2 = 1;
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

    @Column(name = "NOM", nullable = false, length = 100)
    private String nom;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CIF", nullable = false, length = 20)
    private String cif;

    @Column(name = "TIPODNI", nullable = false, precision = 1, scale = 0)
    private Integer tipodni;

    @Column(name = "TIPIVACL2", nullable = false, precision = 1, scale = 0)
    private Integer tipivacl2;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "TIPIVA", nullable = false, length = 1)
    private String tipiva;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "REGIVA", nullable = false, length = 3)
    private String regiva;

    @Column(name = "TANIRPF", nullable = false, precision = 5, scale = 2)
    private BigDecimal tanirpf;

    @Column(name = "TANGASFIN", nullable = false, precision = 5, scale = 2)
    private BigDecimal tangasfin;

    @Column(name = "IRPFBASTOT", nullable = false, precision = 1, scale = 0)
    private Integer irpfbastot;

    @Column(name = "GFINBASTOT", nullable = false, precision = 1, scale = 0)
    private Integer gfinbastot;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CODTER", nullable = false, length = 12)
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
