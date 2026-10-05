package com.digalco.erp.shared.domain.valueobjects.name;

import com.digalco.erp.shared.domain.exception.DomainException;

public final class InvalidNameException extends DomainException {

    private final String fieldName;

    public InvalidNameException(String fieldName) {
        super("Invalid " + fieldName + ": must be non-blank");
        this.fieldName = fieldName;
    }

    public String fieldName() {
        return fieldName;
    }
}
