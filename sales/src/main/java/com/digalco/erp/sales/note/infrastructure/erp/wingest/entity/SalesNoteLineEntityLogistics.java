package com.digalco.erp.sales.note.infrastructure.erp.wingest.entity;

import com.digalco.erp.shared.infrastructure.erp.wingest.converter.TrimmedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Embeddable
public class SalesNoteLineEntityLogistics {

    public SalesNoteLineEntityLogistics() {
        // The bridge always sets explicit timestamps; the DDL DEFAULT getdate()
        // only serves native Wingest clients.
        LocalDateTime now = LocalDateTime.now();
        this.fecent = now;
        this.feccad = now;
        this.fecgar = now;
        // "0" is the Wingest flag value for "no warranty".
        this.ubica = "0";
        this.peso = BigDecimal.ZERO;
    }

    @Column(name = "FECENT", nullable = false)
    private LocalDateTime fecent;

    @Column(name = "FECCAD", nullable = false)
    private LocalDateTime feccad;

    @Column(name = "FECGAR", nullable = false)
    private LocalDateTime fecgar;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "UBIKA", nullable = false, length = 20)
    private String ubica;

    @Column(name = "PESO", nullable = false, precision = 19, scale = 6)
    private BigDecimal peso;

    public LocalDateTime getFecent() { return fecent; }
    public void setFecent(LocalDateTime fecent) { this.fecent = fecent; }

    public LocalDateTime getFeccad() { return feccad; }
    public void setFeccad(LocalDateTime feccad) { this.feccad = feccad; }

    public LocalDateTime getFecgar() { return fecgar; }
    public void setFecgar(LocalDateTime fecgar) { this.fecgar = fecgar; }

    public String getUbica() { return ubica; }
    public void setUbica(String ubica) { this.ubica = ubica; }

    public BigDecimal getPeso() { return peso; }
    public void setPeso(BigDecimal peso) { this.peso = peso; }
}
