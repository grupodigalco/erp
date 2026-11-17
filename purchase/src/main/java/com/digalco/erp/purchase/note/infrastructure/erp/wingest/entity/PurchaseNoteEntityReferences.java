package com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity;

import com.digalco.erp.shared.infrastructure.erp.wingest.converter.TrimmedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;

@Embeddable
public class PurchaseNoteEntityReferences {

    public PurchaseNoteEntityReferences() {
        this.suped = "";
        this.obsint = "";
        this.obsped = "";
        // Total line count of the note.
        this.ultlin = 0;
    }

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "SUPED", nullable = false, length = 50)
    private String suped;

    @Column(name = "OBSINT", nullable = false, length = 1048576)
    private String obsint;

    @Column(name = "OBSPED", nullable = false, length = 1048576)
    private String obsped;

    @Column(name = "ULTLIN", nullable = false)
    private Integer ultlin;

    public String getSuped() { return suped; }
    public void setSuped(String suped) { this.suped = suped; }

    public String getObsint() { return obsint; }
    public void setObsint(String obsint) { this.obsint = obsint; }

    public String getObsped() { return obsped; }
    public void setObsped(String obsped) { this.obsped = obsped; }

    public Integer getUltlin() { return ultlin; }
    public void setUltlin(Integer ultlin) { this.ultlin = ultlin; }
}
