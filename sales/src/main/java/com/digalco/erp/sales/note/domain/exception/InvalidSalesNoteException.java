package com.digalco.erp.sales.note.domain.exception;

import com.digalco.erp.shared.domain.exception.DomainException;

public final class InvalidSalesNoteException extends DomainException {

    private final String fieldName;

    public InvalidSalesNoteException(String fieldName) {
        super("Invalid sales note: '" + fieldName + "' must not be null");
        this.fieldName = fieldName;
    }

    public String fieldName() {
        return fieldName;
    }
}
