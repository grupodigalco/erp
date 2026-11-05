package com.digalco.erp.sales.note.infrastructure.erp.wingest.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.time.LocalDateTime;

@Embeddable
public class SalesNoteEntityDates {

    public SalesNoteEntityDates() {
        // Interpretation B: the bridge always sets explicit timestamps;
        // the DDL DEFAULT getdate() only serves native Wingest clients.
        LocalDateTime now = LocalDateTime.now();
        this.fecalb = now;
        this.fecent = now;
        this.fecped = now;
    }

    @Column(name = "FECALB", nullable = false)
    private LocalDateTime fecalb;

    @Column(name = "FECENT", nullable = false)
    private LocalDateTime fecent;

    @Column(name = "FECPED", nullable = false)
    private LocalDateTime fecped;

    public LocalDateTime getFecalb() { return fecalb; }
    public void setFecalb(LocalDateTime fecalb) { this.fecalb = fecalb; }

    public LocalDateTime getFecent() { return fecent; }
    public void setFecent(LocalDateTime fecent) { this.fecent = fecent; }

    public LocalDateTime getFecped() { return fecped; }
    public void setFecped(LocalDateTime fecped) { this.fecped = fecped; }
}
