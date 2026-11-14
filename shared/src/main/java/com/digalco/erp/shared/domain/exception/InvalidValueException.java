package com.digalco.erp.shared.domain.exception;

public class InvalidValueException extends MalformedPayloadException {

    private final String fieldName;

    private final String value;

    private final String reason;

    public InvalidValueException(String fieldName, String value, String reason) {
        this("Invalid value: '" + fieldName + "' value '" + value + "': " + reason, fieldName, value, reason);
    }

    protected InvalidValueException(String message, String fieldName, String value, String reason) {
        super(message);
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
