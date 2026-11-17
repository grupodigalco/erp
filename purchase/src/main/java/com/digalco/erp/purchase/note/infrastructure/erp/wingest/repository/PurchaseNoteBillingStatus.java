package com.digalco.erp.purchase.note.infrastructure.erp.wingest.repository;

import java.math.BigDecimal;

// Billing state of a purchase note as Wingest holds it. The remote invoicing
// state is not part of the PurchaseNote aggregate, so it lives in
// infrastructure as a read-only projection.
//
// Wingest rule: NUMFAC == 0 means the note is not invoiced; NUMFAC > 0 means
// it already carries an invoice number. IDCOMPRA is never a billing signal.
public record PurchaseNoteBillingStatus(Integer invoiceNumber, Integer invoiceYear, BigDecimal total) {

    public boolean invoiced() {
        return isInvoicedNumber(invoiceNumber);
    }

    // The single definition of the invoice rule: a note is invoiced when it carries an invoice
    // number greater than zero. Every reader of NUMFAC goes through here, so the projection and
    // the entity path can never disagree.
    public static boolean isInvoicedNumber(Integer invoiceNumber) {
        return invoiceNumber != null && invoiceNumber > 0;
    }
}
