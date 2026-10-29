package com.digalco.erp.sales.note.domain.valueobjects;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;

public record BatchNumber(String value) {

    public BatchNumber {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static BatchNumber create(String value) {
        if (value == null) {
            throw new InvalidSalesNoteException("batchNumber");
        }
        if (value.isEmpty() || value.isBlank()) {
            throw new InvalidSalesNoteValueException("batchNumber", value, "must not be empty");
        }
        if (value.contains(" ")) {
            throw new InvalidSalesNoteValueException("batchNumber", value, "must not contain spaces");
        }
        return new BatchNumber(value);
    }
}
