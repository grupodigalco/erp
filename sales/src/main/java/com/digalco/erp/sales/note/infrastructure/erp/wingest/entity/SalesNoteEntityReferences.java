package com.digalco.erp.sales.note.infrastructure.erp.wingest.entity;

import com.digalco.erp.shared.infrastructure.erp.wingest.converter.TrimmedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;

@Embeddable
public class SalesNoteEntityReferences {

    public SalesNoteEntityReferences() {
        this.suped = "";
        this.observa = "";
        this.obsint = "";
        // Total line count of the note.
        this.ultlin = 0L;
    }

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "SUPED", nullable = false, length = 30)
    private String suped;

    @Column(name = "OBSERVA", nullable = false, length = 1048576)
    private String observa;

    @Column(name = "OBSINT", nullable = false, length = 1048576)
    private String obsint;

    @Column(name = "ULTLIN", nullable = false, precision = 19, scale = 0)
    private Long ultlin;

    public String getSuped() { return suped; }
    public void setSuped(String suped) { this.suped = suped; }

    public String getObserva() { return observa; }
    public void setObserva(String observa) { this.observa = observa; }

    public String getObsint() { return obsint; }
    public void setObsint(String obsint) { this.obsint = obsint; }

    public Long getUltlin() { return ultlin; }
    public void setUltlin(Long ultlin) { this.ultlin = ultlin; }
}
