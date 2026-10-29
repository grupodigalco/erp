package com.digalco.erp.sales.note.infrastructure.erp.wingest.entity;

import com.digalco.erp.shared.infrastructure.erp.wingest.converter.TrimmedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;

@Embeddable
public class SalesNoteLineEntityIdentification {

    public SalesNoteLineEntityIdentification() {
        // "B" is the fixed Wingest document-type discriminator for a delivery note.
        this.can = "B";
        this.ejealb = 0;
        this.numalb = 0;
        this.numlin = 0;
        this.idlinea = 0;
    }

    @Convert(converter = TrimmedStringConverter.class)
    @Column(name = "CAN", nullable = false, length = 2)
    private String can;

    @Column(name = "EJEALB", nullable = false, precision = 2, scale = 0)
    private Integer ejealb;

    @Column(name = "NUMALB", nullable = false, precision = 7, scale = 0)
    private Integer numalb;

    @Column(name = "NUMLIN", nullable = false)
    private Integer numlin;

    @Column(name = "IDLINEA", nullable = false)
    private Integer idlinea;

    public String getCan() { return can; }
    public void setCan(String can) { this.can = can; }

    public Integer getEjealb() { return ejealb; }
    public void setEjealb(Integer ejealb) { this.ejealb = ejealb; }

    public Integer getNumalb() { return numalb; }
    public void setNumalb(Integer numalb) { this.numalb = numalb; }

    public Integer getNumlin() { return numlin; }
    public void setNumlin(Integer numlin) { this.numlin = numlin; }

    public Integer getIdlinea() { return idlinea; }
    public void setIdlinea(Integer idlinea) { this.idlinea = idlinea; }
}
