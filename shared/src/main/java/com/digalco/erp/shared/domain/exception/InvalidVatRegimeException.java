package com.digalco.erp.shared.domain.exception;

public final class InvalidVatRegimeException extends DomainException {

    private final String value;

    public InvalidVatRegimeException(String value) {
        super("Invalid vatRegime: '" + value
                + "' must be null or exactly two uppercase alphanumeric characters");
        this.value = value;
    }

    public String value() {
        return value;
    }
}