package com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper;

import com.digalco.erp.shared.domain.exception.DomainException;

// The document carries more payment days than the two columns the external ERP holds
// (DIAPAG1 and DIAPAG2). The days are a round-trip field of the note, so the extra days are
// rejected instead of being silently dropped (ADR-009).
public final class PurchaseNotePaymentDaysTooManyException extends DomainException {

    private final int max;

    private final int actual;

    public PurchaseNotePaymentDaysTooManyException(int max, int actual) {
        super("El albarán de compra declara " + actual + " días de vencimiento y el ERP Externo "
                + "sólo admite " + max + " (columnas DIAPAG1 y DIAPAG2).");
        this.max = max;
        this.actual = actual;
    }

    public int max() {
        return max;
    }

    public int actual() {
        return actual;
    }
}
