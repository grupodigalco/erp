package com.digalco.erp.purchase.note.domain.model.vo;

import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteException;
import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteValueException;

public record BatchNumber(String value) {

    public BatchNumber {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static BatchNumber create(String value) {
        if (value == null) {
            throw new InvalidPurchaseNoteException("batchNumber");
        }
        if (value.isEmpty() || value.isBlank()) {
            throw new InvalidPurchaseNoteValueException("batchNumber", value, "must not be empty");
        }
        if (value.contains(" ")) {
            throw new InvalidPurchaseNoteValueException("batchNumber", value, "must not contain spaces");
        }
        return new BatchNumber(value);
    }
}
