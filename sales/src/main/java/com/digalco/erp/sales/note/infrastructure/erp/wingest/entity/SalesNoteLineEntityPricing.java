package com.digalco.erp.sales.note.infrastructure.erp.wingest.entity;

import com.digalco.erp.shared.infrastructure.erp.wingest.converter.TrimmedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;

@Embeddable
public class SalesNoteLineEntityPricing {

    public SalesNoteLineEntityPricing() {
        this.preven = BigDecimal.ZERO;
        this.precos = BigDecimal.ZERO;
        this.tandto = BigDecimal.ZERO;
        this.subtot = BigDecimal.ZERO;
        this.neto = BigDecimal.ZERO;
        this.tipivaart = "";
    }

    @Column(name = "PREVEN", nullable = false, precision = 19, scale = 6)
    private BigDecimal preven;

    @Column(name = "PRECOS", nullable = false, precision = 19, scale = 6)
    private BigDecimal precos;

    @Column(name = "TANDTO", nullable = false, precision = 6, scale = 2)
    private BigDecimal tandto;

    @Column(name = "SUBTOT", nullable = false, precision = 19, scale = 6)
    private BigDecimal subtot;

    @Column(name = "NETO", nullable = false, precision = 19, scale = 6)
    private BigDecimal neto;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "TIPIVAART", nullable = false, length = 1)
    private String tipivaart;

    public BigDecimal getPreven() { return preven; }
    public void setPreven(BigDecimal preven) { this.preven = preven; }

    public BigDecimal getPrecos() { return precos; }
    public void setPrecos(BigDecimal precos) { this.precos = precos; }

    public BigDecimal getTandto() { return tandto; }
    public void setTandto(BigDecimal tandto) { this.tandto = tandto; }

    public BigDecimal getSubtot() { return subtot; }
    public void setSubtot(BigDecimal subtot) { this.subtot = subtot; }

    public BigDecimal getNeto() { return neto; }
    public void setNeto(BigDecimal neto) { this.neto = neto; }

    public String getTipivaart() { return tipivaart; }
    public void setTipivaart(String tipivaart) { this.tipivaart = tipivaart; }
}
