package com.digalco.erp.shared.domain.valueobjects.temporal;

import com.digalco.erp.shared.domain.exception.DomainException;

import java.time.LocalDateTime;

public final class InvalidRegistrationDateException extends DomainException {

    private final LocalDateTime value;
    private final String reason;

    public InvalidRegistrationDateException(LocalDateTime value, String reason) {
        super("Invalid registration date '" + value + "': " + reason);
        this.value = value;
        this.reason = reason;
    }

    public LocalDateTime value() {
        return value;
    }

    public String reason() {
        return reason;
    }
}