package com.digalco.erp.sales.note.domain.exception;

import com.digalco.erp.shared.domain.exception.InvalidValueException;

public final class InvalidSalesNoteValueException extends InvalidValueException {

    public InvalidSalesNoteValueException(String fieldName, String value, String reason) {
        super("Invalid sales note: '" + fieldName + "' value '" + value + "': " + reason,
                fieldName, value, reason);
    }
}
