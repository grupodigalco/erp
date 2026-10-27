package com.digalco.erp.shared.domain.valueobjects.tax;

import com.digalco.erp.shared.domain.exception.DomainException;

public final class InvalidProductVatTypeException extends DomainException {

    private final String value;

    public InvalidProductVatTypeException(String value) {
        super("Invalid product vat type '" + value
                + "': must be one of N (Normal), R (Reducido), S (Super-Reducido),"
                + " L (Especial), T (Super-Reducido-Especial)");
        this.value = value;
    }

    public String value() {
        return value;
    }
}
