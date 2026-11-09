package com.digalco.erp.sales.note.domain.exception;

import com.digalco.erp.shared.domain.exception.MalformedPayloadException;

public final class InvalidSalesNoteValueException extends MalformedPayloadException {

    private final String fieldName;

    private final String value;

    private final String reason;

    public InvalidSalesNoteValueException(String fieldName, String value, String reason) {
        super("Invalid sales note: '" + fieldName + "' value '" + value + "': " + reason);
        this.fieldName = fieldName;
        this.value = value;
        this.reason = reason;
    }

    public String fieldName() {
        return fieldName;
    }

    public String value() {
        return value;
    }

    public String reason() {
        return reason;
    }
}
