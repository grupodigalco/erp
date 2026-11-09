package com.digalco.erp.purchase.domain.model.vo;

import com.digalco.erp.purchase.domain.exception.InvalidPurchaseNoteValueException;

public record PurchaseNoteNumber(int value) {

    public PurchaseNoteNumber {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static PurchaseNoteNumber create(int value) {
        if (value <= 0) {
            throw new InvalidPurchaseNoteValueException("purchase note number must be greater than 0");
        }
        return new PurchaseNoteNumber(value);
    }
}
