package com.digalco.erp.purchase.application.error;

import com.digalco.erp.shared.domain.exception.DomainException;

public final class PaymentMethodCodeTooLongException extends DomainException {

    public PaymentMethodCodeTooLongException(int max, int actual) {
        super("El código de forma de pago del albarán de compra excede los " + max
                + " caracteres del ERP Externo (tiene " + actual + "). No se puede truncar la forma de pago.");
    }
}
