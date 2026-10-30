package com.digalco.erp.sales.note.infrastructure.erp.wingest.repository;

import java.math.BigDecimal;

// Billing state of a sales note as Wingest holds it. The remote invoicing
// state is not part of the SalesNote aggregate (D-R15), so it lives in
// infrastructure as a read-only projection.
//
// Wingest rule: NUMFAC == 0 means the note is not invoiced; NUMFAC > 0 means
// it already carries an invoice number. IDVENTA is never a billing signal.
public record SalesNoteBillingStatus(Integer invoiceNumber, Integer invoiceYear, BigDecimal total) {

    public boolean invoiced() {
        return invoiceNumber != null && invoiceNumber > 0;
    }
}
