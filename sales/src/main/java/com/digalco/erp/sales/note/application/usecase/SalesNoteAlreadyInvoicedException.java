package com.digalco.erp.sales.note.application.usecase;

import com.digalco.erp.sales.note.domain.valueobjects.NoteNumber;
import com.digalco.erp.shared.domain.exception.DomainException;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;

public final class SalesNoteAlreadyInvoicedException extends DomainException {

    private final Exercise exercise;

    private final NoteNumber number;

    public SalesNoteAlreadyInvoicedException(Exercise exercise, NoteNumber number) {
        super("Sales note '" + exercise.value() + "/" + number.value() + "' is already invoiced in the external ERP");
        this.exercise = exercise;
        this.number = number;
    }

    public Exercise exercise() {
        return exercise;
    }

    public NoteNumber number() {
        return number;
    }
}
