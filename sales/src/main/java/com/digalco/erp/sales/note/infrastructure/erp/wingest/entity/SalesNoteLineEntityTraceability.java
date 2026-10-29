package com.digalco.erp.sales.note.infrastructure.erp.wingest.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;

@Embeddable
public class SalesNoteLineEntityTraceability {

    public SalesNoteLineEntityTraceability() {
        this.serie = "";
        // prediv, subtotdiv and punverdiv stay null: null means "no foreign
        // currency on this document".
    }

    @Column(name = "SERIE", nullable = false, length = 1048576)
    private String serie;

    @Column(name = "PREDIV", precision = 19, scale = 6)
    private BigDecimal prediv;

    @Column(name = "SUBTOTDIV", precision = 19, scale = 6)
    private BigDecimal subtotdiv;

    @Column(name = "PUNVERDIV", precision = 19, scale = 6)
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
