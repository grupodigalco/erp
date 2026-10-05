package com.digalco.erp.shared.domain.valueobjects.contact;

import com.digalco.erp.shared.domain.exception.DomainException;

public final class InvalidEmailException extends DomainException {

    private final String value;
    private final String reason;

    public InvalidEmailException(String value, String reason) {
        super("Invalid email '" + value + "': " + reason);
        this.value = value;
        this.reason = reason;
    }

    public String value() {
        return value;
    }

    public String reason() {
        return reason;
    }
}
