package com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper;

import com.digalco.erp.shared.domain.exception.DomainException;

// The code of the payment method that the bridge is about to write does not fit in the FORPAG
// column of the external ERP. The code travels printed on the documents the ERP produces, so it
// is a round-trip field: it is rejected and never truncated (ADR-009). The name of the payment
// method never reaches this column: it is resolved into a code by the catalogue.
public final class PurchaseNotePaymentMethodTooLongException extends DomainException {

    private final int max;

    private final int actual;

    public PurchaseNotePaymentMethodTooLongException(int max, int actual) {
        super("El código de la forma de pago del albarán de compra excede los " + max
                + " caracteres de la columna FORPAG del ERP Externo (tiene " + actual
                + "). No se puede truncar el código de la forma de pago.");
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
