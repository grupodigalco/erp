package com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.time.LocalDateTime;

@Embeddable
public class PurchaseNoteEntityDates {

    public PurchaseNoteEntityDates() {
        // The bridge always sets explicit timestamps; the DDL DEFAULT getdate() only serves
        // native Wingest clients.
        LocalDateTime now = LocalDateTime.now();
        this.fecalb = now;
        this.fecped = now;
    }

    @Column(name = "FECALB", nullable = false)
    private LocalDateTime fecalb;

    @Column(name = "FECPED", nullable = false)
    private LocalDateTime fecped;

    public LocalDateTime getFecalb() { return fecalb; }
    public void setFecalb(LocalDateTime fecalb) { this.fecalb = fecalb; }

    public LocalDateTime getFecped() { return fecped; }
    public void setFecped(LocalDateTime fecped) { this.fecped = fecped; }
}
