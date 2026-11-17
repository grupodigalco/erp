package com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public class PurchaseNoteEntityBilling {

    public PurchaseNoteEntityBilling() {
        // DDL defaults: EJEFAC and NUMFAC default to 0 (not invoiced).
        this.ejefac = 0;
        this.numfac = 0;
    }

    @Column(name = "EJEFAC", nullable = false, precision = 2, scale = 0)
    private Integer ejefac;

    @Column(name = "NUMFAC", nullable = false, precision = 7, scale = 0)
    private Integer numfac;

    public Integer getEjefac() { return ejefac; }
    public void setEjefac(Integer ejefac) { this.ejefac = ejefac; }

    public Integer getNumfac() { return numfac; }
    public void setNumfac(Integer numfac) { this.numfac = numfac; }
}
