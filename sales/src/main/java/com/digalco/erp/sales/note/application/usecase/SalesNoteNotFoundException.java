package com.digalco.erp.sales.note.application.usecase;

import com.digalco.erp.shared.domain.exception.NotFoundException;

public final class SalesNoteNotFoundException extends NotFoundException {

    private final Integer exercise;

    private final Integer number;

    public SalesNoteNotFoundException(Integer exercise, Integer number) {
        super("Sales note '" + exercise + "/" + number + "' does not exist in the external ERP");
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
