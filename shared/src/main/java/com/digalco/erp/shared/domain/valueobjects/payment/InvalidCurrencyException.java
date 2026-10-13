package com.digalco.erp.shared.domain.valueobjects.payment;

import com.digalco.erp.shared.domain.exception.DomainException;

public final class InvalidCurrencyException extends DomainException {

    private final String value;

    public InvalidCurrencyException(String value) {
        super("Invalid currency: '" + value
                + "' must be null or one of EUR, GBP, USD (case-insensitive)");
        this.value = value;
    }

    public String value() {
        return value;
    }
}