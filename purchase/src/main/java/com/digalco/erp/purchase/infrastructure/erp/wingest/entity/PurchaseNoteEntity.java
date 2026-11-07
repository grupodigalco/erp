package com.digalco.erp.purchase.infrastructure.erp.wingest.entity;

import jakarta.persistence.Embedded;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "albfaccp")
public class PurchaseNoteEntity {

    public PurchaseNoteEntity() {
    }

    @EmbeddedId
    private PurchaseNoteEntityId id;

    @Embedded
    private PurchaseNoteEntityIdentification identification = new PurchaseNoteEntityIdentification();

    @Embedded
    private PurchaseNoteEntityBilling billing = new PurchaseNoteEntityBilling();

    @Embedded
    private PurchaseNoteEntityAudit audit = new PurchaseNoteEntityAudit();

    @Embedded
    private PurchaseNoteEntityDates dates = new PurchaseNoteEntityDates();

    @Embedded
    private PurchaseNoteEntityCommercialConditions commercialConditions = new PurchaseNoteEntityCommercialConditions();

    @Embedded
    private PurchaseNoteEntityTotals totals = new PurchaseNoteEntityTotals();

    public PurchaseNoteEntityId getId() { return id; }
    public void setId(PurchaseNoteEntityId id) { this.id = id; }

    public PurchaseNoteEntityIdentification getIdentification() { return identification; }
    public void setIdentification(PurchaseNoteEntityIdentification identification) { this.identification = identification; }

    public PurchaseNoteEntityBilling getBilling() { return billing; }
    public void setBilling(PurchaseNoteEntityBilling billing) { this.billing = billing; }

    public PurchaseNoteEntityAudit getAudit() { return audit; }
    public void setAudit(PurchaseNoteEntityAudit audit) { this.audit = audit; }

    public PurchaseNoteEntityDates getDates() { return dates; }
    public void setDates(PurchaseNoteEntityDates dates) { this.dates = dates; }

    public PurchaseNoteEntityCommercialConditions getCommercialConditions() { return commercialConditions; }
    public void setCommercialConditions(PurchaseNoteEntityCommercialConditions commercialConditions) { this.commercialConditions = commercialConditions; }

    public PurchaseNoteEntityTotals getTotals() { return totals; }
    public void setTotals(PurchaseNoteEntityTotals totals) { this.totals = totals; }
}
