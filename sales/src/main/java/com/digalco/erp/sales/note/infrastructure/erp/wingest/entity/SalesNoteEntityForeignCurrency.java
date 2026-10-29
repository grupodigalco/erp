package com.digalco.erp.sales.note.infrastructure.erp.wingest.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;

// Amounts expressed in the document currency. Null means "no foreign
// currency on this document": these columns are only written when the
// document currency is not EUR.
@Embeddable
public class SalesNoteEntityForeignCurrency {

    @Column(name = "TOTDIV", precision = 19, scale = 6)
    private BigDecimal totdiv;

    @Column(name = "DESPRODIV", precision = 19, scale = 6)
    private BigDecimal desprodiv;

    @Column(name = "GASFINDIV", precision = 19, scale = 6)
    private BigDecimal gasfindiv;

    @Column(name = "IMPPORDIV", precision = 19, scale = 6)
    private BigDecimal imppordiv;

    @Column(name = "PUNVERDIV", precision = 19, scale = 6)
    private BigDecimal punverdiv;

    @Column(name = "IMPIRPFDIV", precision = 19, scale = 6)
    private BigDecimal impirpfdiv;

    @Column(name = "IBIRPFDIV", precision = 19, scale = 6)
    private BigDecimal ibirpfdiv;

    @Column(name = "IMPBAS1DIV", precision = 19, scale = 6)
    private BigDecimal impbas1div;

    @Column(name = "IMPBAS2DIV", precision = 19, scale = 6)
    private BigDecimal impbas2div;

    @Column(name = "IMPBAS3DIV", precision = 19, scale = 6)
    private BigDecimal impbas3div;

    @Column(name = "IMPBAS4DIV", precision = 19, scale = 6)
    private BigDecimal impbas4div;

    @Column(name = "IMPBAS5DIV", precision = 19, scale = 6)
    private BigDecimal impbas5div;

    @Column(name = "IMPIVA1DIV", precision = 19, scale = 6)
    private BigDecimal impiva1div;

    @Column(name = "IMPIVA2DIV", precision = 19, scale = 6)
    private BigDecimal impiva2div;

    @Column(name = "IMPIVA3DIV", precision = 19, scale = 6)
    private BigDecimal impiva3div;

    @Column(name = "IMPIVA4DIV", precision = 19, scale = 6)
    private BigDecimal impiva4div;

    @Column(name = "IMPIVA5DIV", precision = 19, scale = 6)
    private BigDecimal impiva5div;

    @Column(name = "IMPREC1DIV", precision = 19, scale = 6)
    private BigDecimal imprec1div;

    @Column(name = "IMPREC2DIV", precision = 19, scale = 6)
    private BigDecimal imprec2div;

    @Column(name = "IMPREC3DIV", precision = 19, scale = 6)
    private BigDecimal imprec3div;

    @Column(name = "IMPREC4DIV", precision = 19, scale = 6)
    private BigDecimal imprec4div;

    @Column(name = "IMPREC5DIV", precision = 19, scale = 6)
    private BigDecimal imprec5div;

    public BigDecimal getTotdiv() { return totdiv; }
    public void setTotdiv(BigDecimal totdiv) { this.totdiv = totdiv; }

    public BigDecimal getDesprodiv() { return desprodiv; }
    public void setDesprodiv(BigDecimal desprodiv) { this.desprodiv = desprodiv; }

    public BigDecimal getGasfindiv() { return gasfindiv; }
    public void setGasfindiv(BigDecimal gasfindiv) { this.gasfindiv = gasfindiv; }

    public BigDecimal getImppordiv() { return imppordiv; }
    public void setImppordiv(BigDecimal imppordiv) { this.imppordiv = imppordiv; }

    public BigDecimal getPunverdiv() { return punverdiv; }
    public void setPunverdiv(BigDecimal punverdiv) { this.punverdiv = punverdiv; }

    public BigDecimal getImpirpfdiv() { return impirpfdiv; }
    public void setImpirpfdiv(BigDecimal impirpfdiv) { this.impirpfdiv = impirpfdiv; }

    public BigDecimal getIbirpfdiv() { return ibirpfdiv; }
    public void setIbirpfdiv(BigDecimal ibirpfdiv) { this.ibirpfdiv = ibirpfdiv; }

    public BigDecimal getImpbas1div() { return impbas1div; }
    public void setImpbas1div(BigDecimal impbas1div) { this.impbas1div = impbas1div; }

    public BigDecimal getImpbas2div() { return impbas2div; }
    public void setImpbas2div(BigDecimal impbas2div) { this.impbas2div = impbas2div; }

    public BigDecimal getImpbas3div() { return impbas3div; }
    public void setImpbas3div(BigDecimal impbas3div) { this.impbas3div = impbas3div; }

    public BigDecimal getImpbas4div() { return impbas4div; }
    public void setImpbas4div(BigDecimal impbas4div) { this.impbas4div = impbas4div; }

    public BigDecimal getImpbas5div() { return impbas5div; }
    public void setImpbas5div(BigDecimal impbas5div) { this.impbas5div = impbas5div; }

    public BigDecimal getImpiva1div() { return impiva1div; }
    public void setImpiva1div(BigDecimal impiva1div) { this.impiva1div = impiva1div; }

    public BigDecimal getImpiva2div() { return impiva2div; }
    public void setImpiva2div(BigDecimal impiva2div) { this.impiva2div = impiva2div; }

    public BigDecimal getImpiva3div() { return impiva3div; }
    public void setImpiva3div(BigDecimal impiva3div) { this.impiva3div = impiva3div; }

    public BigDecimal getImpiva4div() { return impiva4div; }
    public void setImpiva4div(BigDecimal impiva4div) { this.impiva4div = impiva4div; }

    public BigDecimal getImpiva5div() { return impiva5div; }
    public void setImpiva5div(BigDecimal impiva5div) { this.impiva5div = impiva5div; }

    public BigDecimal getImprec1div() { return imprec1div; }
    public void setImprec1div(BigDecimal imprec1div) { this.imprec1div = imprec1div; }

    public BigDecimal getImprec2div() { return imprec2div; }
    public void setImprec2div(BigDecimal imprec2div) { this.imprec2div = imprec2div; }

    public BigDecimal getImprec3div() { return imprec3div; }
    public void setImprec3div(BigDecimal imprec3div) { this.imprec3div = imprec3div; }

    public BigDecimal getImprec4div() { return imprec4div; }
    public void setImprec4div(BigDecimal imprec4div) { this.imprec4div = imprec4div; }

    public BigDecimal getImprec5div() { return imprec5div; }
    public void setImprec5div(BigDecimal imprec5div) { this.imprec5div = imprec5div; }
}
