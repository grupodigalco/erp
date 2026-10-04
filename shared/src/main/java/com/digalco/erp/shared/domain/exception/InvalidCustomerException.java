package com.digalco.erp.shared.domain.exception;

public final class InvalidCustomerException extends DomainException {

    private final String fieldName;

    public InvalidCustomerException(String fieldName) {
        super("Invalid customer: '" + fieldName + "' must not be null");
        this.fieldName = fieldName;
    }

    public String fieldName() {
        return fieldName;
    }
}
