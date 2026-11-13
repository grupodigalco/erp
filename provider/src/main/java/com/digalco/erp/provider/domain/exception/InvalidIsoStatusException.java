package com.digalco.erp.provider.domain.exception;

import com.digalco.erp.shared.domain.exception.MalformedPayloadException;

public final class InvalidIsoStatusException extends MalformedPayloadException {

    private final String value;
    private final String reason;

    public InvalidIsoStatusException(String value, String reason) {
        super("Invalid isoStatus '" + value + "': " + reason);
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
