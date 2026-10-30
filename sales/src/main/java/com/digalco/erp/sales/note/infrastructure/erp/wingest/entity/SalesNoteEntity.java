package com.digalco.erp.sales.note.infrastructure.erp.wingest.entity;

import jakarta.persistence.Embedded;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "albfacca")
public class SalesNoteEntity {

    public SalesNoteEntity() {
    }

    @EmbeddedId
    private SalesNoteEntityId id;

    @Embedded
    private SalesNoteEntityIdentification identification = new SalesNoteEntityIdentification();

    @Embedded
    private SalesNoteEntityBilling billing = new SalesNoteEntityBilling();

    @Embedded
    private SalesNoteEntityAudit audit = new SalesNoteEntityAudit();

    @Embedded
    private SalesNoteEntityDates dates = new SalesNoteEntityDates();

    @Embedded
    private SalesNoteEntityCommercialConditions commercialConditions = new SalesNoteEntityCommercialConditions();

    @Embedded
    private SalesNoteEntityShipping shipping = new SalesNoteEntityShipping();

    @Embedded
    private SalesNoteEntityReferences references = new SalesNoteEntityReferences();

    @Embedded
    private SalesNoteEntityTaxConfiguration taxConfiguration = new SalesNoteEntityTaxConfiguration();

    @Embedded
    private SalesNoteEntityTotals totals = new SalesNoteEntityTotals();

    @Embedded
    private SalesNoteEntityForeignCurrency foreignCurrency = new SalesNoteEntityForeignCurrency();

    public SalesNoteEntityId getId() { return id; }
    public void setId(SalesNoteEntityId id) { this.id = id; }

    public SalesNoteEntityIdentification getIdentification() { return identification; }
    public void setIdentification(SalesNoteEntityIdentification identification) { this.identification = identification; }

    public SalesNoteEntityBilling getBilling() { return billing; }
    public void setBilling(SalesNoteEntityBilling billing) { this.billing = billing; }

    public SalesNoteEntityAudit getAudit() { return audit; }
    public void setAudit(SalesNoteEntityAudit audit) { this.audit = audit; }

    public SalesNoteEntityDates getDates() { return dates; }
    public void setDates(SalesNoteEntityDates dates) { this.dates = dates; }

    public SalesNoteEntityCommercialConditions getCommercialConditions() { return commercialConditions; }
    public void setCommercialConditions(SalesNoteEntityCommercialConditions commercialConditions) { this.commercialConditions = commercialConditions; }

    public SalesNoteEntityShipping getShipping() { return shipping; }
    public void setShipping(SalesNoteEntityShipping shipping) { this.shipping = shipping; }

    public SalesNoteEntityReferences getReferences() { return references; }
    public void setReferences(SalesNoteEntityReferences references) { this.references = references; }

    public SalesNoteEntityTaxConfiguration getTaxConfiguration() { return taxConfiguration; }
    public void setTaxConfiguration(SalesNoteEntityTaxConfiguration taxConfiguration) { this.taxConfiguration = taxConfiguration; }

    public SalesNoteEntityTotals getTotals() { return totals; }
    public void setTotals(SalesNoteEntityTotals totals) { this.totals = totals; }

    public SalesNoteEntityForeignCurrency getForeignCurrency() { return foreignCurrency; }
    public void setForeignCurrency(SalesNoteEntityForeignCurrency foreignCurrency) { this.foreignCurrency = foreignCurrency; }
}
