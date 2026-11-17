package com.digalco.erp.purchase.note.domain.exception;

import com.digalco.erp.shared.domain.exception.DomainException;

public final class InvalidObservationTextException extends DomainException {

    private final String value;

    private final String reason;

    public InvalidObservationTextException(String value, String reason) {
        super("Invalid observation text '" + value + "': " + reason);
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
