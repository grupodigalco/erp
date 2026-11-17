package com.digalco.erp.purchase.note.domain.exception;

import com.digalco.erp.shared.domain.exception.InvalidValueException;

public final class InvalidPurchaseNoteValueException extends InvalidValueException {

    public InvalidPurchaseNoteValueException(String fieldName, String value, String reason) {
        super("Invalid purchase note: '" + fieldName + "' value '" + value + "': " + reason,
                fieldName, value, reason);
    }
}
