package com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity;

import com.digalco.erp.shared.infrastructure.erp.wingest.converter.TrimmedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;

@Embeddable
public class PurchaseNoteEntityShipping {

    public PurchaseNoteEntityShipping() {
        this.codtra = 0;
        this.tippor = "";
        this.imppor = BigDecimal.ZERO;
        this.tracking = "";
        this.peso = BigDecimal.ZERO;
        this.vol = BigDecimal.ZERO;
    }

    @Column(name = "CODTRA", nullable = false, precision = 7, scale = 0)
    private Integer codtra;

    @Column(name = "TIPPOR", nullable = false, length = 75)
    private String tippor;

    @Column(name = "IMPPOR", nullable = false, precision = 19, scale = 6)
    private BigDecimal imppor;

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "tracking", nullable = false, length = 30)
    private String tracking;

    @Column(name = "PESO", nullable = false, precision = 19, scale = 6)
    private BigDecimal peso;

    @Column(name = "VOL", nullable = false, precision = 19, scale = 6)
    private BigDecimal vol;

    public Integer getCodtra() { return codtra; }
    public void setCodtra(Integer codtra) { this.codtra = codtra; }

    public String getTippor() { return tippor; }
    public void setTippor(String tippor) { this.tippor = tippor; }

    public BigDecimal getImppor() { return imppor; }
    public void setImppor(BigDecimal imppor) { this.imppor = imppor; }

    public String getTracking() { return tracking; }
    public void setTracking(String tracking) { this.tracking = tracking; }

    public BigDecimal getPeso() { return peso; }
    public void setPeso(BigDecimal peso) { this.peso = peso; }

    public BigDecimal getVol() { return vol; }
    public void setVol(BigDecimal vol) { this.vol = vol; }
}
