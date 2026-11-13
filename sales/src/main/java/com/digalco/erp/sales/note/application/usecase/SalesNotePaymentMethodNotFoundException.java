package com.digalco.erp.sales.note.application.usecase;

import com.digalco.erp.shared.domain.exception.MissingReferenceException;

public final class SalesNotePaymentMethodNotFoundException extends MissingReferenceException {

    private final String paymentMethodName;

    public SalesNotePaymentMethodNotFoundException(String paymentMethodName) {
        super("payment_method_not_found",
                "Payment method '" + paymentMethodName + "' does not exist in the external ERP");
        this.paymentMethodName = paymentMethodName;
    }

    public String paymentMethodName() {
        return paymentMethodName;
    }
}
