package com.digalco.erp.sales.note.infrastructure.erp.wingest.entity;

import com.digalco.erp.sales.note.domain.valueobjects.BillingSeries;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.billing.BillingSeriesColumnTranslator;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public class SalesNoteEntityIdentification {

    public SalesNoteEntityIdentification() {
        this.codcli = 0;
        // Wingest series default for a new document.
        this.serfac = BillingSeriesColumnTranslator.toColumn(BillingSeries.MAIN);
    }

    @Column(name = "CODCLI", nullable = false, precision = 7, scale = 0)
    private Integer codcli;

    @Column(name = "SERFAC", nullable = false, precision = 2, scale = 0)
    private Integer serfac;

    public Integer getCodcli() { return codcli; }
    public void setCodcli(Integer codcli) { this.codcli = codcli; }

    public Integer getSerfac() { return serfac; }
    public void setSerfac(Integer serfac) { this.serfac = serfac; }
}
