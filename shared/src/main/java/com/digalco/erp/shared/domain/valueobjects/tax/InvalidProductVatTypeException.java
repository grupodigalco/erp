package com.digalco.erp.shared.domain.valueobjects.tax;

import com.digalco.erp.shared.domain.exception.DomainException;

public final class InvalidProductVatTypeException extends DomainException {

    private final String value;

    public InvalidProductVatTypeException(String value) {
        super("Invalid product vat type '" + value
                + "': must be one of STANDARD, REDUCED, SUPER_REDUCED, SPECIAL,"
                + " SUPER_REDUCED_SPECIAL");
        this.value = value;
    }

    public String value() {
        return value;
    }
}
