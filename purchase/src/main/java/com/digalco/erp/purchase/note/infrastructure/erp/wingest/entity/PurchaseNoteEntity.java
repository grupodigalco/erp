package com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity;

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

    @Embedded
    private PurchaseNoteEntityTaxConfiguration taxConfiguration = new PurchaseNoteEntityTaxConfiguration();

    @Embedded
    private PurchaseNoteEntityReferences references = new PurchaseNoteEntityReferences();

    @Embedded
    private PurchaseNoteEntityShipping shipping = new PurchaseNoteEntityShipping();

    @Embedded
    private PurchaseNoteEntityForeignCurrency foreignCurrency = new PurchaseNoteEntityForeignCurrency();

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

    public PurchaseNoteEntityTaxConfiguration getTaxConfiguration() { return taxConfiguration; }
    public void setTaxConfiguration(PurchaseNoteEntityTaxConfiguration taxConfiguration) { this.taxConfiguration = taxConfiguration; }

    public PurchaseNoteEntityReferences getReferences() { return references; }
    public void setReferences(PurchaseNoteEntityReferences references) { this.references = references; }

    public PurchaseNoteEntityShipping getShipping() { return shipping; }
    public void setShipping(PurchaseNoteEntityShipping shipping) { this.shipping = shipping; }

    public PurchaseNoteEntityForeignCurrency getForeignCurrency() { return foreignCurrency; }
    public void setForeignCurrency(PurchaseNoteEntityForeignCurrency foreignCurrency) { this.foreignCurrency = foreignCurrency; }
}
