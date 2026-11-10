package com.digalco.erp.purchase.domain.model.vo;

import com.digalco.erp.purchase.domain.exception.InvalidPurchaseNoteException;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;

public record PurchaseNoteId(Exercise exercise, PurchaseNoteNumber number) {

    public PurchaseNoteId {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static PurchaseNoteId create(Exercise exercise, PurchaseNoteNumber number) {
        if (exercise == null) {
            throw new InvalidPurchaseNoteException("purchase note id must have an exercise");
        }
        if (number == null) {
            throw new InvalidPurchaseNoteException("purchase note id must have a number");
        }
        return new PurchaseNoteId(exercise, number);
    }

    public static PurchaseNoteId create(int exerciseValue, int number) {
        return create(Exercise.create(exerciseValue), PurchaseNoteNumber.create(number));
    }
}
