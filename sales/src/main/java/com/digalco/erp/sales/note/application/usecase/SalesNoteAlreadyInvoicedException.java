package com.digalco.erp.sales.note.application.usecase;

import com.digalco.erp.sales.note.domain.valueobjects.SalesNoteId;
import com.digalco.erp.shared.domain.exception.DomainException;

public final class SalesNoteAlreadyInvoicedException extends DomainException {

    private final SalesNoteId id;

    public SalesNoteAlreadyInvoicedException(SalesNoteId id) {
        super("Sales note '" + id.exercise().value() + "/" + id.number().value()
                + "' is already invoiced in the external ERP");
        this.id = id;
    }

    public SalesNoteId id() {
        return id;
    }
}
