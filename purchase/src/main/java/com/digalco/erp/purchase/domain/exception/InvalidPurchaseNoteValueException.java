package com.digalco.erp.purchase.domain.exception;

import com.digalco.erp.shared.domain.exception.MalformedPayloadException;

public final class InvalidPurchaseNoteValueException extends MalformedPayloadException {

    public InvalidPurchaseNoteValueException(String message) {
        super(message);
    }
}
