package com.digalco.erp.provider.domain.exception;

import com.digalco.erp.shared.domain.exception.DomainException;

public final class InvalidProviderException extends DomainException {

    private final String fieldName;

    public InvalidProviderException(String fieldName) {
        super("Invalid provider: '" + fieldName + "' must not be null");
        this.fieldName = fieldName;
    }

    public String fieldName() {
        return fieldName;
    }
}