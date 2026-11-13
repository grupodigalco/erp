package com.digalco.erp.purchase.application.usecase;

import com.digalco.erp.purchase.domain.model.vo.PurchaseNoteNumber;
import com.digalco.erp.shared.domain.exception.ConflictException;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;

public final class PurchaseNoteAlreadyInvoicedException extends ConflictException {

    private final Exercise exercise;

    private final PurchaseNoteNumber number;

    public PurchaseNoteAlreadyInvoicedException(Exercise exercise, PurchaseNoteNumber number) {
        super("already_invoiced", "Purchase note '" + exercise.value() + "/" + number.value()
                + "' is already invoiced in the external ERP");
        this.exercise = exercise;
        this.number = number;
    }

    public Exercise exercise() {
        return exercise;
    }

    public PurchaseNoteNumber number() {
        return number;
    }
}
