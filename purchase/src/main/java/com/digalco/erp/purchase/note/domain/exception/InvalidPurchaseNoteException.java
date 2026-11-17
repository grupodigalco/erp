package com.digalco.erp.purchase.note.domain.exception;

import com.digalco.erp.shared.domain.exception.MalformedPayloadException;

public final class InvalidPurchaseNoteException extends MalformedPayloadException {

    private final String fieldName;

    public InvalidPurchaseNoteException(String fieldName) {
        super("Invalid purchase note: '" + fieldName + "' must not be null");
        this.fieldName = fieldName;
    }

    public String fieldName() {
        return fieldName;
    }
}
