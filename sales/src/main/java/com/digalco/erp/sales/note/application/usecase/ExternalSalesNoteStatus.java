package com.digalco.erp.sales.note.application.usecase;

import java.math.BigDecimal;

public record ExternalSalesNoteStatus(
        boolean exists,
        boolean invoiced,
        BigDecimal total
) {

    public static ExternalSalesNoteStatus notFound() {
        return new ExternalSalesNoteStatus(false, false, null);
    }
}
