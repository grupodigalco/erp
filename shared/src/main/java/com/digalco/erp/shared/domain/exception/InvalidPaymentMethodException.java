package com.digalco.erp.shared.domain.exception;

public final class InvalidPaymentMethodException extends DomainException {

    private final String fieldName;

    public InvalidPaymentMethodException(String fieldName) {
        super("Invalid payment method: '" + fieldName + "' must not be null");
        this.fieldName = fieldName;
    }

    public String fieldName() {
        return fieldName;
    }
}
