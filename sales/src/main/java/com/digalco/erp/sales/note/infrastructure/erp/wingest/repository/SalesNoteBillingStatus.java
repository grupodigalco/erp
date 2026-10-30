package com.digalco.erp.sales.note.infrastructure.erp.wingest.repository;

import java.math.BigDecimal;

// Billing state of a sales note as Wingest holds it. The remote invoicing
// state is not part of the SalesNote aggregate (D-R15), so it lives in
// infrastructure as a read-only projection.
public record SalesNoteBillingStatus(Long invoiceId, BigDecimal total) {

    public boolean invoiced() {
        return invoiceId != null && invoiceId > 0;
    }
}
