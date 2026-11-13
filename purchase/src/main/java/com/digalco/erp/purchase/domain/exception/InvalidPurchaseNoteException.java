package com.digalco.erp.purchase.domain.exception;

import com.digalco.erp.shared.domain.exception.DomainException;

// The invariant of the purchase note aggregate. It is a DomainException and not a
// MalformedPayloadException because the aggregate is built from a payload that is well formed:
// the rule that is broken belongs to the business, not to the format of the request.
public final class InvalidPurchaseNoteException extends DomainException {

    public InvalidPurchaseNoteException(String message) {
        super(message);
    }
}
