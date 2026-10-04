package com.digalco.erp.shared.domain.exception;

public final class InvalidCodeException extends DomainException {

    private final int value;

    public InvalidCodeException(int value) {
        super("Invalid code value: " + value + " (must be > 0)");
        this.value = value;
    }

    public int value() {
        return value;
    }
}
