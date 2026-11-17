package com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public class PurchaseNoteEntityIdentification {

    public PurchaseNoteEntityIdentification() {
        this.codpro = 0;
        this.serfac = 0;
    }

    @Column(name = "CODPRO", nullable = false, precision = 7, scale = 0)
    private Integer codpro;

    @Column(name = "SERFAC", nullable = false, precision = 2, scale = 0)
    private Integer serfac;

    public Integer getCodpro() { return codpro; }
    public void setCodpro(Integer codpro) { this.codpro = codpro; }

    public Integer getSerfac() { return serfac; }
    public void setSerfac(Integer serfac) { this.serfac = serfac; }
}
