package com.digalco.erp.sales.note.application.usecase;

import com.digalco.erp.shared.domain.exception.DomainException;

public final class SalesNoteAlreadyInvoicedException extends DomainException {

    private final Integer exercise;

    private final Integer series;

    private final Integer number;

    public SalesNoteAlreadyInvoicedException(Integer exercise, Integer series, Integer number) {
        super("Sales note '" + exercise + "/" + series + "/" + number + "' is already invoiced in the external ERP");
        this.exercise = exercise;
        this.series = series;
        this.number = number;
    }

    public Integer exercise() {
        return exercise;
    }

    public Integer series() {
        return series;
    }

    public Integer number() {
        return number;
    }
}
