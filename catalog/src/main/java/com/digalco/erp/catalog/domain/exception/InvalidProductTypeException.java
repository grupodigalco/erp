package com.digalco.erp.catalog.domain.exception;

import com.digalco.erp.shared.domain.exception.DomainException;

public final class InvalidProductTypeException extends DomainException {

    private final String value;
    private final String reason;

    public InvalidProductTypeException(String value, String reason) {
        super("Invalid product type '" + value + "': " + reason);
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
