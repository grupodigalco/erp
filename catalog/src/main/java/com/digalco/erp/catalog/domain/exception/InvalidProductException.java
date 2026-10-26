package com.digalco.erp.catalog.domain.exception;

import com.digalco.erp.shared.domain.exception.DomainException;

public final class InvalidProductException extends DomainException {

    private final String fieldName;

    public InvalidProductException(String fieldName) {
        super("Invalid product: '" + fieldName + "' must not be null");
        this.fieldName = fieldName;
    }

    public String fieldName() {
        return fieldName;
    }
}
