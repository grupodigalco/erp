package com.digalco.erp.purchase.infrastructure.erp.wingest.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;

@Embeddable
public class PurchaseNoteEntityTotals {

    public PurchaseNoteEntityTotals() {
        this.totfac = BigDecimal.ZERO;
        this.impbas1 = BigDecimal.ZERO;
        this.impiva1 = BigDecimal.ZERO;
    }

    @Column(name = "TOTFAC", nullable = false, precision = 19, scale = 6)
    private BigDecimal totfac;

    @Column(name = "IMPBAS1", nullable = false, precision = 19, scale = 6)
    private BigDecimal impbas1;

    @Column(name = "IMPIVA1", nullable = false, precision = 19, scale = 6)
    private BigDecimal impiva1;

    public BigDecimal getTotfac() { return totfac; }
    public void setTotfac(BigDecimal totfac) { this.totfac = totfac; }

    public BigDecimal getImpbas1() { return impbas1; }
    public void setImpbas1(BigDecimal impbas1) { this.impbas1 = impbas1; }

    public BigDecimal getImpiva1() { return impiva1; }
    public void setImpiva1(BigDecimal impiva1) { this.impiva1 = impiva1; }
}
