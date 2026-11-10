package com.digalco.erp.sales.note.application.usecase;

import com.digalco.erp.sales.note.domain.valueobjects.SalesNoteId;
import com.digalco.erp.shared.domain.exception.ConflictException;

public final class SalesNoteAlreadyInvoicedException extends ConflictException {

    private final SalesNoteId id;

    public SalesNoteAlreadyInvoicedException(SalesNoteId id) {
        super("already_invoiced", "Sales note '" + id.exercise().value() + "/" + id.number().value()
                + "' is already invoiced in the external ERP");
        this.id = id;
    }

    public SalesNoteId id() {
        return id;
    }
}
