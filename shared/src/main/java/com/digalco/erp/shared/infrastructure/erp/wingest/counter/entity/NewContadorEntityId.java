package com.digalco.erp.shared.infrastructure.erp.wingest.counter.entity;

import com.digalco.erp.shared.infrastructure.erp.wingest.converter.TrimmedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class NewContadorEntityId implements Serializable {

    private static final long serialVersionUID = 1L;

    @Column(name = "CAN", length = 2, nullable = false)
    @Convert(converter = TrimmedStringConverter.class)
    private String can;

    @Column(name = "EJE", nullable = false, precision = 2, scale = 0)
    private int eje;

    @Column(name = "ELEMENTO", length = 15, nullable = false)
    @Convert(converter = TrimmedStringConverter.class)
    private String elemento;

    public NewContadorEntityId() {
        // Hibernate requires a no-arg constructor. Initialise the char(N)
        // fields to "" (the converter trims "" to "" on write — the safe
        // default) and the numeric key part to its DDL default.
        this.can = "";
        this.elemento = "";
        this.eje = 0;          // DDL: EJE numeric(2,0) DEFAULT 0
    }

    public NewContadorEntityId(String can, int eje, String elemento) {
        this.can = can;
        this.eje = eje;
        this.elemento = elemento;
    }

    public static NewContadorEntityId forSalesNote(int eje) {
        return new NewContadorEntityId("B", storedExercise(eje), "NUMALBCLI");
    }

    public static NewContadorEntityId forPurchaseNote(int eje) {
        return new NewContadorEntityId("B", storedExercise(eje), "NUMALBPRO");
    }

    public static NewContadorEntityId forCustomer() {
        return new NewContadorEntityId("ZZ", 99, "CODCLI");
    }

    public static NewContadorEntityId forProvider() {
        return new NewContadorEntityId("ZZ", 99, "CODPRO");
    }

    public static NewContadorEntityId forSalesId() {
        return new NewContadorEntityId("ZZ", 99, "IDVENTA");
    }

    public static NewContadorEntityId forPurchaseId() {
        return new NewContadorEntityId("ZZ", 99, "IDCOMPRA");
    }

    public static NewContadorEntityId forShippingLineId() {
        return new NewContadorEntityId("ZZ", 99, "IDENVLIN");
    }

    public static NewContadorEntityId forRelatedAccount() {
        return new NewContadorEntityId("ZZ", 99, "ACUENREL");
    }

    public static NewContadorEntityId forLineId() {
        return new NewContadorEntityId("ZZ", 99, "IDLINEA");
    }

    // The fiscal exercise of a note counter is keyed the way Wingest stores it: the EJE column
    // is a two digit column, so the key carries the two digit form of the exercise and the note
    // and its counter always share the same exercise (ADR-037).
    private static int storedExercise(int eje) {
        return eje % 100;
    }

    public String getCan() {
        return can;
    }

    public void setCan(String can) {
        this.can = can;
    }

    public int getEje() {
        return eje;
    }

    public void setEje(int eje) {
        this.eje = eje;
    }

    public String getElemento() {
        return elemento;
    }

    public void setElemento(String elemento) {
        this.elemento = elemento;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof NewContadorEntityId other)) {
            return false;
        }
        return eje == other.eje
                && Objects.equals(can, other.can)
                && Objects.equals(elemento, other.elemento);
    }

    @Override
    public int hashCode() {
        return Objects.hash(can, eje, elemento);
    }

    @Override
    public String toString() {
        return "NewContadorEntityId{can='" + can + "', eje=" + eje + ", elemento='" + elemento + "'}";
    }
}
