package com.digalco.erp.sales.note.application.usecase;

import com.digalco.erp.shared.domain.exception.DomainException;

public final class SalesNoteAlreadyInvoicedException extends DomainException {

    private final Integer exercise;

    private final Integer series;

    private final Integer number;

    public SalesNoteAlreadyInvoicedException(Integer exercise, Integer series, Integer number) {
        this("Sales note '" + exercise + "/" + series + "/" + number + "' is already invoiced in the external ERP",
                exercise, series, number);
    }

    // The billing series is an attribute of the row, never part of its identity: the deletion
    // path only knows the exercise and the number, so it cannot name the series.
    public static SalesNoteAlreadyInvoicedException forNoteWithoutSeries(Integer exercise, Integer number) {
        return new SalesNoteAlreadyInvoicedException(
                "Sales note '" + exercise + "/" + number + "' is already invoiced in the external ERP",
                exercise, null, number);
    }

    private SalesNoteAlreadyInvoicedException(String message, Integer exercise, Integer series, Integer number) {
        super(message);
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
