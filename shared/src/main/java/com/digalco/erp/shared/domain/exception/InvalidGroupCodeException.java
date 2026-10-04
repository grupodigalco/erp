package com.digalco.erp.shared.domain.exception;

public final class InvalidGroupCodeException extends DomainException {

    private final int value;

    public InvalidGroupCodeException(int value) {
        super("Invalid group code value: " + value + " (must be > 0)");
        this.value = value;
    }

    public int value() {
        return value;
    }
}