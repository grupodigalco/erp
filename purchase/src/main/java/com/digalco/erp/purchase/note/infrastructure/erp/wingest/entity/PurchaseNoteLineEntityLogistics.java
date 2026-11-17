package com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Embeddable
public class PurchaseNoteLineEntityLogistics {

    public PurchaseNoteLineEntityLogistics() {
        // The bridge always sets explicit timestamps; the DDL DEFAULT '19000101' only serves
        // native Wingest clients.
        this.fecent = LocalDateTime.now();
        this.peso = BigDecimal.ZERO;
        this.vol = BigDecimal.ZERO;
    }

    @Column(name = "FECENT", nullable = false)
    private LocalDateTime fecent;

    @Column(name = "PESO", nullable = false, precision = 19, scale = 6)
    private BigDecimal peso;

    @Column(name = "VOL", nullable = false, precision = 19, scale = 6)
    private BigDecimal vol;

    public LocalDateTime getFecent() { return fecent; }
    public void setFecent(LocalDateTime fecent) { this.fecent = fecent; }

    public BigDecimal getPeso() { return peso; }
    public void setPeso(BigDecimal peso) { this.peso = peso; }

    public BigDecimal getVol() { return vol; }
    public void setVol(BigDecimal vol) { this.vol = vol; }
}
