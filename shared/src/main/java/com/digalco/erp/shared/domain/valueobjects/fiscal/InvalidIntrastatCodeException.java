package com.digalco.erp.shared.domain.valueobjects.fiscal;

import com.digalco.erp.shared.domain.exception.MalformedPayloadException;

public final class InvalidIntrastatCodeException extends MalformedPayloadException {

    private final String value;

    private final String reason;

    public InvalidIntrastatCodeException(String value, String reason) {
        super("Invalid intrastat code '" + value + "': " + reason);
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
