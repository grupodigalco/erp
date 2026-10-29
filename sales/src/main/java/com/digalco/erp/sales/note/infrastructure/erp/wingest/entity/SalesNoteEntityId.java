package com.digalco.erp.sales.note.infrastructure.erp.wingest.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class SalesNoteEntityId implements Serializable {

    public static final long serialVersionUID = 1L;

    public SalesNoteEntityId() {
        // "B" is the fixed Wingest document-type discriminator for a delivery note.
        this.can = "B";
        this.ejealb = 0;
        this.numalb = 0;
    }

    @Column(name = "CAN", nullable = false, length = 2)
    private String can;

    @Column(name = "EJEALB", nullable = false, precision = 2, scale = 0)
    private Integer ejealb;

    @Column(name = "NUMALB", nullable = false, precision = 7, scale = 0)
    private Integer numalb;

    public String getCan() { return can; }
    public void setCan(String can) { this.can = can; }

    public Integer getEjealb() { return ejealb; }
    public void setEjealb(Integer ejealb) { this.ejealb = ejealb; }

    public Integer getNumalb() { return numalb; }
    public void setNumalb(Integer numalb) { this.numalb = numalb; }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof SalesNoteEntityId that)) {
            return false;
        }
        return Objects.equals(can, that.can)
                && Objects.equals(ejealb, that.ejealb)
                && Objects.equals(numalb, that.numalb);
    }

    @Override
    public int hashCode() {
        return Objects.hash(can, ejealb, numalb);
    }
}
