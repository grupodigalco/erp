package com.digalco.erp.provider.infrastructure.erp.wingest.entity;

import com.digalco.erp.provider.domain.valueobjects.IsoStatus;
import com.digalco.erp.provider.infrastructure.erp.wingest.converter.TrimmedStringConverter;
import com.digalco.erp.provider.infrastructure.erp.wingest.mapper.commercial.ProviderIsoStatusColumnTranslator;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;

@Embeddable
public class ProviderEntityCommercial {

    public ProviderEntityCommercial() {
        this.tippor = "";
        this.tandespro = BigDecimal.ZERO;
        this.tandescom = BigDecimal.ZERO;
        this.codpun = 0;
        // Project rule: estiso is always the Wingest code of the ISO status
        // ("0" = IsoStatus.NONE). Datom never sends a null iso_status, so the
        // bridge always writes the code; the DDL DEFAULT '' is unused.
        // Same pattern as IRPFBASTOT=1.
        this.estiso = ProviderIsoStatusColumnTranslator.toColumn(IsoStatus.NONE);
        this.envped = false;
        this.trans = false;
        this.actcom = false;
        this.punver = false;
        this.acreedor = false;
    }

    @Column(name = "TIPPOR", nullable = false, length = 75)
    private String tippor;

    @Column(name = "TANDESPRO", nullable = false, precision = 5, scale = 2)
    private BigDecimal tandespro;

    @Column(name = "TANDESCOM", nullable = false, precision = 5, scale = 2)
    private BigDecimal tandescom;

    @Column(name = "CODPUN", nullable = false, precision = 7, scale = 0)
    private Integer codpun;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "ESTISO", nullable = false, length = 4)
    private String estiso;

    @Column(name = "ENVPED", nullable = false)
    private boolean envped;

    @Column(name = "TRANS", nullable = false)
    private boolean trans;

    @Column(name = "ACTCOM", nullable = false)
    private boolean actcom;

    @Column(name = "PUNVER", nullable = false)
    private boolean punver;

    @Column(name = "ACREEDOR", nullable = false)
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
