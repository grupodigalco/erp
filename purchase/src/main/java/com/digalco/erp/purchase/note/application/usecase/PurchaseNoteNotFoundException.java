package com.digalco.erp.purchase.note.application.usecase;

import com.digalco.erp.shared.domain.exception.NotFoundException;

public final class PurchaseNoteNotFoundException extends NotFoundException {

    private final Integer exercise;

    private final Integer number;

    public PurchaseNoteNotFoundException(Integer exercise, Integer number) {
        super("Purchase note '" + exercise + "/" + number + "' does not exist in the external ERP");
        this.exercise = exercise;
        this.number = number;
    }

    public Integer exercise() {
        return exercise;
    }

    public Integer number() {
        return number;
    }
}
