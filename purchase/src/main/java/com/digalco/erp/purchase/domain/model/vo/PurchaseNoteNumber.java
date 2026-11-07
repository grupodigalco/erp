package com.digalco.erp.purchase.domain.model.vo;

public record PurchaseNoteNumber(int value) {

    public PurchaseNoteNumber {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static PurchaseNoteNumber create(int value) {
        if (value <= 0) {
            throw new IllegalArgumentException("purchase note number must be greater than 0");
        }
        return new PurchaseNoteNumber(value);
    }
}
