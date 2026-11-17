package com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinColumns;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "albfaclp")
public class PurchaseNoteLineEntity {

    public PurchaseNoteLineEntity() {
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "IDRECNO", nullable = false)
    private Integer idrecno;

    @Embedded
    private PurchaseNoteLineEntityIdentification identification = new PurchaseNoteLineEntityIdentification();

    @Embedded
    private PurchaseNoteLineEntityItem item = new PurchaseNoteLineEntityItem();

    @Embedded
    private PurchaseNoteLineEntityPricing pricing = new PurchaseNoteLineEntityPricing();

    @Embedded
    private PurchaseNoteLineEntityTraceability traceability = new PurchaseNoteLineEntityTraceability();

    @Embedded
    private PurchaseNoteLineEntityLogistics logistics = new PurchaseNoteLineEntityLogistics();

    // Read-only navigation: CAN/EJEALB/NUMALB are writable columns owned by
    // the identification embeddable.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
            @JoinColumn(name = "CAN", referencedColumnName = "CAN", insertable = false, updatable = false),
            @JoinColumn(name = "EJEALB", referencedColumnName = "EJEALB", insertable = false, updatable = false),
            @JoinColumn(name = "NUMALB", referencedColumnName = "NUMALB", insertable = false, updatable = false)
    })
    private PurchaseNoteEntity note;

    public Integer getIdrecno() { return idrecno; }
    public void setIdrecno(Integer idrecno) { this.idrecno = idrecno; }

    public PurchaseNoteLineEntityIdentification getIdentification() { return identification; }
    public void setIdentification(PurchaseNoteLineEntityIdentification identification) { this.identification = identification; }

    public PurchaseNoteLineEntityItem getItem() { return item; }
    public void setItem(PurchaseNoteLineEntityItem item) { this.item = item; }

    public PurchaseNoteLineEntityPricing getPricing() { return pricing; }
    public void setPricing(PurchaseNoteLineEntityPricing pricing) { this.pricing = pricing; }

    public PurchaseNoteLineEntityTraceability getTraceability() { return traceability; }
    public void setTraceability(PurchaseNoteLineEntityTraceability traceability) { this.traceability = traceability; }

    public PurchaseNoteLineEntityLogistics getLogistics() { return logistics; }
    public void setLogistics(PurchaseNoteLineEntityLogistics logistics) { this.logistics = logistics; }

    public PurchaseNoteEntity getNote() { return note; }
    public void setNote(PurchaseNoteEntity note) { this.note = note; }
}
