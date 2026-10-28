package com.digalco.erp.shared.domain.valueobjects.money;

import com.digalco.erp.shared.domain.exception.DomainException;

public final class InvalidExchangeRateException extends DomainException {

    private final String fieldName;

    private final String value;

    private final String reason;

    public InvalidExchangeRateException(String fieldName, String value, String reason) {
        super("Invalid exchange rate: '" + fieldName + "' value '" + value + "': " + reason);
        this.fieldName = fieldName;
        this.value = value;
        this.reason = reason;
    }

    public String fieldName() {
        return fieldName;
    }

    public String value() {
        return value;
    }

    public String reason() {
        return reason;
    }
}
