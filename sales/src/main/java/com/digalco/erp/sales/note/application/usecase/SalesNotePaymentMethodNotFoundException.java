package com.digalco.erp.sales.note.application.usecase;

import com.digalco.erp.shared.domain.exception.DomainException;

public final class SalesNotePaymentMethodNotFoundException extends DomainException {

    private final String paymentMethodName;

    public SalesNotePaymentMethodNotFoundException(String paymentMethodName) {
        super("Payment method '" + paymentMethodName + "' does not exist in the external ERP");
        this.paymentMethodName = paymentMethodName;
    }

    public String paymentMethodName() {
        return paymentMethodName;
    }
}
