package com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity;

import com.digalco.erp.shared.infrastructure.erp.wingest.converter.TrimmedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;

@Embeddable
public class PurchaseNoteLineEntityPricing {

    public PurchaseNoteLineEntityPricing() {
        this.pre = BigDecimal.ZERO;
        this.precos = BigDecimal.ZERO;
        this.subtot = BigDecimal.ZERO;
        this.tandto = BigDecimal.ZERO;
        this.tipivaart = "";
    }

    @Column(name = "PRE", nullable = false, precision = 19, scale = 6)
    private BigDecimal pre;

    @Column(name = "PRECOS", nullable = false, precision = 19, scale = 6)
    private BigDecimal precos;

    @Column(name = "SUBTOT", nullable = false, precision = 19, scale = 6)
    private BigDecimal subtot;

    @Column(name = "TANDTO", nullable = false, precision = 6, scale = 2)
    private BigDecimal tandto;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "TIPIVAART", nullable = false, length = 1)
    private String tipivaart;

    public BigDecimal getPre() { return pre; }
    public void setPre(BigDecimal pre) { this.pre = pre; }

    public BigDecimal getPrecos() { return precos; }
    public void setPrecos(BigDecimal precos) { this.precos = precos; }

    public BigDecimal getSubtot() { return subtot; }
    public void setSubtot(BigDecimal subtot) { this.subtot = subtot; }

    public BigDecimal getTandto() { return tandto; }
    public void setTandto(BigDecimal tandto) { this.tandto = tandto; }

    public String getTipivaart() { return tipivaart; }
    public void setTipivaart(String tipivaart) { this.tipivaart = tipivaart; }
}
