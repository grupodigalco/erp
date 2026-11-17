package com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;

// Amounts expressed in the document currency. The Wingest DDL forbids null in these
// columns (NOT NULL DEFAULT 0), so a line without foreign currency persists zero
// and the currency of the document is what tells the reader that the group is absent.
@Embeddable
public class PurchaseNoteLineEntityTraceability {

    public PurchaseNoteLineEntityTraceability() {
        this.serie = "";
        this.prediv = BigDecimal.ZERO;
        this.subtotdiv = BigDecimal.ZERO;
        this.punverdiv = BigDecimal.ZERO;
    }

    @Column(name = "SERIE", nullable = false, length = 1048576)
    private String serie;

    @Column(name = "PREDIV", precision = 19, scale = 6, nullable = false)
    private BigDecimal prediv;

    @Column(name = "SUBTOTDIV", precision = 19, scale = 6, nullable = false)
    private BigDecimal subtotdiv;

    @Column(name = "PUNVERDIV", precision = 19, scale = 6, nullable = false)
    private BigDecimal punverdiv;

    public String getSerie() { return serie; }
    public void setSerie(String serie) { this.serie = serie; }

    public BigDecimal getPrediv() { return prediv; }
    public void setPrediv(BigDecimal prediv) { this.prediv = prediv; }

    public BigDecimal getSubtotdiv() { return subtotdiv; }
    public void setSubtotdiv(BigDecimal subtotdiv) { this.subtotdiv = subtotdiv; }

    public BigDecimal getPunverdiv() { return punverdiv; }
    public void setPunverdiv(BigDecimal punverdiv) { this.punverdiv = punverdiv; }
}
