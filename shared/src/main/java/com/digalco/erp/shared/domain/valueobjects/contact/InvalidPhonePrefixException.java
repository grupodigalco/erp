package com.digalco.erp.shared.domain.valueobjects.contact;

import com.digalco.erp.shared.domain.exception.DomainException;

public final class InvalidPhonePrefixException extends DomainException {

    private final String value;

    public InvalidPhonePrefixException(String value, String reason) {
        super("Invalid phone prefix [" + value + "]: " + reason);
        this.value = value;
    }

    public String value() {
        return value;
    }
}