package com.digalco.erp.purchase.note.application.usecase;

import com.digalco.erp.shared.domain.exception.TechnicalFailureException;

// The payment method catalogue could not be read. It is not a defect of the payload, so it is
// deliberately not a DomainException: the HTTP edge reports it as a server error and never as a
// client error.
public final class PurchaseNotePaymentMethodLookupException extends TechnicalFailureException {

    private final String technicalMessage;

    public PurchaseNotePaymentMethodLookupException(String technicalMessage) {
        super(technicalMessage);
        this.technicalMessage = technicalMessage;
    }

    public String technicalMessage() {
        return technicalMessage;
    }
}
