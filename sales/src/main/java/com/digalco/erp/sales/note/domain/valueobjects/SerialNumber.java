package com.digalco.erp.sales.note.domain.valueobjects;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;

public record SerialNumber(String value) {

    public SerialNumber {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static SerialNumber create(String value) {
        if (value == null) {
            throw new InvalidSalesNoteException("serialNumber");
        }
        if (value.isEmpty() || value.isBlank()) {
            throw new InvalidSalesNoteValueException("serialNumber", value, "must not be empty");
        }
        if (value.contains(" ")) {
            throw new InvalidSalesNoteValueException("serialNumber", value, "must not contain spaces");
        }
        return new SerialNumber(value);
    }
}
