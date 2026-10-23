package com.digalco.erp.customer.infrastructure.erp.wingest.entity;

import com.digalco.erp.customer.infrastructure.erp.wingest.mapper.commercial.WingestAgentCode;
import com.digalco.erp.shared.infrastructure.erp.wingest.converter.TrimmedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;

@Embeddable
public class CustomerEntityCommercial {

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "TIPFAC", nullable = false, length = 2)
    private String tipfac;

    @Column(name = "RIECON", nullable = false, precision = 19, scale = 6)
    private BigDecimal riecon;

    @Column(name = "CONRIE", nullable = false)
    private boolean conrie;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "TIPCLI", nullable = false, length = 5)
    private String tipcli;

    @Column(name = "CODREP", nullable = false, precision = 7, scale = 0)
    private Integer codrep;

    @Column(name = "TIPPOR", nullable = false, length = 75)
    private String tippor;

    public CustomerEntityCommercial() {
        this.tipfac = "";
        this.riecon = BigDecimal.ZERO;
        this.conrie = false;
        this.tipcli = "";
        this.codrep = WingestAgentCode.NONE.code();
        this.tippor = "";
    }

    public String getTipfac() { return tipfac; }
    public void setTipfac(String tipfac) { this.tipfac = tipfac; }

    public BigDecimal getRiecon() { return riecon; }
    public void setRiecon(BigDecimal riecon) { this.riecon = riecon; }

    public boolean isConrie() { return conrie; }
    public void setConrie(boolean conrie) { this.conrie = conrie; }

    public String getTipcli() { return tipcli; }
    public void setTipcli(String tipcli) { this.tipcli = tipcli; }

    public Integer getCodrep() { return codrep; }
    public void setCodrep(Integer codrep) { this.codrep = codrep; }

    public String getTippor() { return tippor; }
    public void setTippor(String tippor) { this.tippor = tippor; }
}
