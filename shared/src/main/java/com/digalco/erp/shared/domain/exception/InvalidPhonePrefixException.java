package com.digalco.erp.shared.domain.exception;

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