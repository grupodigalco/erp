package com.digalco.erp.shared.domain.valueobjects.contact;

import com.digalco.erp.shared.domain.exception.DomainException;

public final class InvalidPhoneNumberException extends DomainException {

    private final String field;
    private final String value;
    private final String reason;

    public InvalidPhoneNumberException(String field, String value, String reason) {
        super("Invalid phone number (" + field + "='" + value + "'): " + reason);
        this.field = field;
        this.value = value;
        this.reason = reason;
    }

    public String field() {
        return field;
    }

    public String value() {
        return value;
    }

    public String reason() {
        return reason;
    }
}
