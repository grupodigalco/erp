package com.digalco.erp.purchase.note.domain.model.vo;

import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteException;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.domain.valueobjects.fiscal.NoteNumber;

public record PurchaseNoteId(Exercise exercise, NoteNumber number) {

    public PurchaseNoteId {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static PurchaseNoteId create(Exercise exercise, NoteNumber number) {
        if (exercise == null) {
            throw new InvalidPurchaseNoteException("id.exercise");
        }
        if (number == null) {
            throw new InvalidPurchaseNoteException("id.number");
        }
        return new PurchaseNoteId(exercise, number);
    }

    public static PurchaseNoteId create(int exerciseValue, int numberValue) {
        return create(Exercise.create(exerciseValue), NoteNumber.create(numberValue));
    }
}
