package com.digalco.erp.sales.note.infrastructure.erp.wingest.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;

@Embeddable
public class SalesNoteEntityTotals {

    public SalesNoteEntityTotals() {
        this.neto = BigDecimal.ZERO;
        this.totcos = BigDecimal.ZERO;
        this.impdespro = BigDecimal.ZERO;
        this.impbas1 = BigDecimal.ZERO;
        this.impbas2 = BigDecimal.ZERO;
        this.impbas3 = BigDecimal.ZERO;
        this.impbas4 = BigDecimal.ZERO;
        this.impbas5 = BigDecimal.ZERO;
        this.impiva1 = BigDecimal.ZERO;
        this.impiva2 = BigDecimal.ZERO;
        this.impiva3 = BigDecimal.ZERO;
        this.impiva4 = BigDecimal.ZERO;
        this.impiva5 = BigDecimal.ZERO;
        this.imprec1 = BigDecimal.ZERO;
        this.imprec2 = BigDecimal.ZERO;
        this.imprec3 = BigDecimal.ZERO;
        this.imprec4 = BigDecimal.ZERO;
        this.imprec5 = BigDecimal.ZERO;
        this.tanirpf = BigDecimal.ZERO;
        this.impbasirpf = BigDecimal.ZERO;
        this.impirpf = BigDecimal.ZERO;
        this.totfac = BigDecimal.ZERO;
    }

    @Column(name = "NETO", nullable = false, precision = 19, scale = 6)
    private BigDecimal neto;

    @Column(name = "TOTCOS", nullable = false, precision = 19, scale = 6)
    private BigDecimal totcos;

    @Column(name = "IMPDESPRO", nullable = false, precision = 19, scale = 6)
    private BigDecimal impdespro;

    @Column(name = "IMPBAS1", nullable = false, precision = 19, scale = 6)
    private BigDecimal impbas1;

    @Column(name = "IMPBAS2", nullable = false, precision = 19, scale = 6)
    private BigDecimal impbas2;

    @Column(name = "IMPBAS3", nullable = false, precision = 19, scale = 6)
    private BigDecimal impbas3;

    @Column(name = "IMPBAS4", nullable = false, precision = 19, scale = 6)
    private BigDecimal impbas4;

    @Column(name = "IMPBAS5", nullable = false, precision = 19, scale = 6)
    private BigDecimal impbas5;

    @Column(name = "IMPIVA1", nullable = false, precision = 19, scale = 6)
    private BigDecimal impiva1;

    @Column(name = "IMPIVA2", nullable = false, precision = 19, scale = 6)
    private BigDecimal impiva2;

    @Column(name = "IMPIVA3", nullable = false, precision = 19, scale = 6)
    private BigDecimal impiva3;

    @Column(name = "IMPIVA4", nullable = false, precision = 19, scale = 6)
    private BigDecimal impiva4;

    @Column(name = "IMPIVA5", nullable = false, precision = 19, scale = 6)
    private BigDecimal impiva5;

    @Column(name = "IMPREC1", nullable = false, precision = 19, scale = 6)
    private BigDecimal imprec1;

    @Column(name = "IMPREC2", nullable = false, precision = 19, scale = 6)
    private BigDecimal imprec2;

    @Column(name = "IMPREC3", nullable = false, precision = 19, scale = 6)
    private BigDecimal imprec3;

    @Column(name = "IMPREC4", nullable = false, precision = 19, scale = 6)
    private BigDecimal imprec4;

    @Column(name = "IMPREC5", nullable = false, precision = 19, scale = 6)
    private BigDecimal imprec5;

    @Column(name = "TANIRPF", nullable = false, precision = 5, scale = 2)
    private BigDecimal tanirpf;

    @Column(name = "IMPBASIRPF", nullable = false, precision = 19, scale = 6)
    private BigDecimal impbasirpf;

    @Column(name = "IMPIRPF", nullable = false, precision = 19, scale = 6)
    private BigDecimal impirpf;

    @Column(name = "TOTFAC", nullable = false, precision = 19, scale = 6)
    private BigDecimal totfac;

    public BigDecimal getNeto() { return neto; }
    public void setNeto(BigDecimal neto) { this.neto = neto; }

    public BigDecimal getTotcos() { return totcos; }
    public void setTotcos(BigDecimal totcos) { this.totcos = totcos; }

    public BigDecimal getImpdespro() { return impdespro; }
    public void setImpdespro(BigDecimal impdespro) { this.impdespro = impdespro; }

    public BigDecimal getImpbas1() { return impbas1; }
    public void setImpbas1(BigDecimal impbas1) { this.impbas1 = impbas1; }

    public BigDecimal getImpbas2() { return impbas2; }
    public void setImpbas2(BigDecimal impbas2) { this.impbas2 = impbas2; }

    public BigDecimal getImpbas3() { return impbas3; }
    public void setImpbas3(BigDecimal impbas3) { this.impbas3 = impbas3; }

    public BigDecimal getImpbas4() { return impbas4; }
    public void setImpbas4(BigDecimal impbas4) { this.impbas4 = impbas4; }

    public BigDecimal getImpbas5() { return impbas5; }
    public void setImpbas5(BigDecimal impbas5) { this.impbas5 = impbas5; }

    public BigDecimal getImpiva1() { return impiva1; }
    public void setImpiva1(BigDecimal impiva1) { this.impiva1 = impiva1; }

    public BigDecimal getImpiva2() { return impiva2; }
    public void setImpiva2(BigDecimal impiva2) { this.impiva2 = impiva2; }

    public BigDecimal getImpiva3() { return impiva3; }
    public void setImpiva3(BigDecimal impiva3) { this.impiva3 = impiva3; }

    public BigDecimal getImpiva4() { return impiva4; }
    public void setImpiva4(BigDecimal impiva4) { this.impiva4 = impiva4; }

    public BigDecimal getImpiva5() { return impiva5; }
    public void setImpiva5(BigDecimal impiva5) { this.impiva5 = impiva5; }

    public BigDecimal getImprec1() { return imprec1; }
    public void setImprec1(BigDecimal imprec1) { this.imprec1 = imprec1; }

    public BigDecimal getImprec2() { return imprec2; }
    public void setImprec2(BigDecimal imprec2) { this.imprec2 = imprec2; }

    public BigDecimal getImprec3() { return imprec3; }
    public void setImprec3(BigDecimal imprec3) { this.imprec3 = imprec3; }

    public BigDecimal getImprec4() { return imprec4; }
    public void setImprec4(BigDecimal imprec4) { this.imprec4 = imprec4; }

    public BigDecimal getImprec5() { return imprec5; }
    public void setImprec5(BigDecimal imprec5) { this.imprec5 = imprec5; }

    public BigDecimal getTanirpf() { return tanirpf; }
    public void setTanirpf(BigDecimal tanirpf) { this.tanirpf = tanirpf; }

    public BigDecimal getImpbasirpf() { return impbasirpf; }
    public void setImpbasirpf(BigDecimal impbasirpf) { this.impbasirpf = impbasirpf; }

    public BigDecimal getImpirpf() { return impirpf; }
    public void setImpirpf(BigDecimal impirpf) { this.impirpf = impirpf; }

    public BigDecimal getTotfac() { return totfac; }
    public void setTotfac(BigDecimal totfac) { this.totfac = totfac; }
}
