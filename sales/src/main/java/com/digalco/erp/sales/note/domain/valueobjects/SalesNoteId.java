package com.digalco.erp.sales.note.domain.valueobjects;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.domain.valueobjects.fiscal.NoteNumber;

public record SalesNoteId(Exercise exercise, NoteNumber number) {

    public SalesNoteId {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static SalesNoteId create(Exercise exercise, NoteNumber number) {
        if (exercise == null) {
            throw new InvalidSalesNoteException("id.exercise");
        }
        if (number == null) {
            throw new InvalidSalesNoteException("id.number");
        }
        return new SalesNoteId(exercise, number);
    }

    public static SalesNoteId create(int exerciseValue, int numberValue) {
        return create(Exercise.create(exerciseValue), NoteNumber.create(numberValue));
    }
}
