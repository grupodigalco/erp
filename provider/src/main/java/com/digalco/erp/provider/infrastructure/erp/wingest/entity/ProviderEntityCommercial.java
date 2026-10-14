package com.digalco.erp.provider.infrastructure.erp.wingest.entity;

import jakarta.persistence.Embeddable;

import java.math.BigDecimal;

@Embeddable
public class ProviderEntityCommercial {

    public ProviderEntityCommercial() {
        this.tippor = "";
        this.tandespro = BigDecimal.ZERO;
        this.tandescom = BigDecimal.ZERO;
        this.codpun = 0;
        // Project rule: estiso is always the ordinal-as-string ("0" = IsoStatus.NONE).
        // Datom never sends a null iso_status, so the bridge always writes the
        // ordinal; the DDL DEFAULT '' is unused. Same pattern as IRPFBASTOT=1.
        this.estiso = "0";
        this.envped = false;
        this.trans = false;
        this.actcom = false;
        this.punver = false;
        this.acreedor = false;
    }

    private String tippor;
    private BigDecimal tandespro;
    private BigDecimal tandescom;
    private Integer codpun;
    private String estiso;
    private boolean envped;
    private boolean trans;
    private boolean actcom;
    private boolean punver;
    private boolean acreedor;

    public String getTippor() { return tippor; }
    public void setTippor(String tippor) { this.tippor = tippor; }

    public BigDecimal getTandespro() { return tandespro; }
    public void setTandespro(BigDecimal tandespro) { this.tandespro = tandespro; }

    public BigDecimal getTandescom() { return tandescom; }
    public void setTandescom(BigDecimal tandescom) { this.tandescom = tandescom; }

    public Integer getCodpun() { return codpun; }
    public void setCodpun(Integer codpun) { this.codpun = codpun; }

    public String getEstiso() { return estiso; }
    public void setEstiso(String estiso) { this.estiso = estiso; }

    public boolean isEnvped() { return envped; }
    public void setEnvped(boolean envped) { this.envped = envped; }

    public boolean isTrans() { return trans; }
    public void setTrans(boolean trans) { this.trans = trans; }

    public boolean isActcom() { return actcom; }
    public void setActcom(boolean actcom) { this.actcom = actcom; }

    public boolean isPunver() { return punver; }
    public void setPunver(boolean punver) { this.punver = punver; }

    public boolean isAcreedor() { return acreedor; }
    public void setAcreedor(boolean acreedor) { this.acreedor = acreedor; }
}
