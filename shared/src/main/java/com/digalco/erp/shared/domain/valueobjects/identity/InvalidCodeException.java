package com.digalco.erp.shared.domain.valueobjects.identity;

import com.digalco.erp.shared.domain.exception.MalformedPayloadException;

public final class InvalidCodeException extends MalformedPayloadException {

    private final int value;

    public InvalidCodeException(int value) {
        super("Invalid code value: " + value + " (must be > 0)");
        this.value = value;
    }

    public int value() {
        return value;
    }
}
