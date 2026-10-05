package com.digalco.erp.shared.domain.valueobjects.geography;

import com.digalco.erp.shared.domain.exception.DomainException;

public final class InvalidCountryException extends DomainException {

    private final String value;

    public InvalidCountryException(String value, String reason) {
        super("Invalid pais [" + value + "]: " + reason);
        this.value = value;
    }

    public String value() {
        return value;
    }
}
