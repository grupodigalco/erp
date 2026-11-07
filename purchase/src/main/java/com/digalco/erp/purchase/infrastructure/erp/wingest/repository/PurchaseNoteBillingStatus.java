package com.digalco.erp.purchase.infrastructure.erp.wingest.repository;

import java.math.BigDecimal;

// Billing state of a purchase note as Wingest holds it. The remote invoicing
// state is not part of the PurchaseNote aggregate, so it lives in
// infrastructure as a read-only projection.
//
// Wingest rule: NUMFAC == 0 means the note is not invoiced; NUMFAC > 0 means
// it already carries an invoice number. IDCOMPRA is never a billing signal.
public record PurchaseNoteBillingStatus(Integer invoiceNumber, Integer invoiceYear, BigDecimal total) {

    public boolean invoiced() {
        return invoiceNumber != null && invoiceNumber > 0;
    }
}
