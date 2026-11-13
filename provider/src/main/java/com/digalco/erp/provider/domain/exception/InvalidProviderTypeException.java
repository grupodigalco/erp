package com.digalco.erp.provider.domain.exception;

import com.digalco.erp.shared.domain.exception.MalformedPayloadException;

public final class InvalidProviderTypeException extends MalformedPayloadException {

    private final String value;
    private final String reason;

    public InvalidProviderTypeException(String value, String reason) {
        super("Invalid providerType '" + value + "': " + reason);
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
