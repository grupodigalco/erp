package com.digalco.erp.sales.note.infrastructure.erp.wingest.entity;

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
@Table(name = "albfacli")
public class SalesNoteLineEntity {

    public SalesNoteLineEntity() {
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "IDRECNO", nullable = false)
    private Integer idrecno;

    @Embedded
    private SalesNoteLineEntityIdentification identification = new SalesNoteLineEntityIdentification();

    @Embedded
    private SalesNoteLineEntityHeaderData headerData = new SalesNoteLineEntityHeaderData();

    @Embedded
    private SalesNoteLineEntityItem item = new SalesNoteLineEntityItem();

    @Embedded
    private SalesNoteLineEntityPricing pricing = new SalesNoteLineEntityPricing();

    @Embedded
    private SalesNoteLineEntityLogistics logistics = new SalesNoteLineEntityLogistics();

    @Embedded
    private SalesNoteLineEntityTraceability traceability = new SalesNoteLineEntityTraceability();

    // Read-only navigation: CAN/EJEALB/NUMALB are writable columns owned by
    // the identification embeddable.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
            @JoinColumn(name = "CAN", referencedColumnName = "CAN", insertable = false, updatable = false),
            @JoinColumn(name = "EJEALB", referencedColumnName = "EJEALB", insertable = false, updatable = false),
            @JoinColumn(name = "NUMALB", referencedColumnName = "NUMALB", insertable = false, updatable = false)
    })
    private SalesNoteEntity note;

    public Integer getIdrecno() { return idrecno; }
    public void setIdrecno(Integer idrecno) { this.idrecno = idrecno; }

    public SalesNoteLineEntityIdentification getIdentification() { return identification; }
    public void setIdentification(SalesNoteLineEntityIdentification identification) { this.identification = identification; }

    public SalesNoteLineEntityHeaderData getHeaderData() { return headerData; }
    public void setHeaderData(SalesNoteLineEntityHeaderData headerData) { this.headerData = headerData; }

    public SalesNoteLineEntityItem getItem() { return item; }
    public void setItem(SalesNoteLineEntityItem item) { this.item = item; }

    public SalesNoteLineEntityPricing getPricing() { return pricing; }
    public void setPricing(SalesNoteLineEntityPricing pricing) { this.pricing = pricing; }

    public SalesNoteLineEntityLogistics getLogistics() { return logistics; }
    public void setLogistics(SalesNoteLineEntityLogistics logistics) { this.logistics = logistics; }

    public SalesNoteLineEntityTraceability getTraceability() { return traceability; }
    public void setTraceability(SalesNoteLineEntityTraceability traceability) { this.traceability = traceability; }

    public SalesNoteEntity getNote() { return note; }
    public void setNote(SalesNoteEntity note) { this.note = note; }
}
