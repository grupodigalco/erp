package com.digalco.erp.purchase.note.application.usecase;

import com.digalco.erp.purchase.note.domain.model.vo.PurchaseNoteId;
import com.digalco.erp.shared.domain.exception.ConflictException;

public final class PurchaseNoteAlreadyInvoicedException extends ConflictException {

    private final PurchaseNoteId id;

    public PurchaseNoteAlreadyInvoicedException(PurchaseNoteId id) {
        super("already_invoiced", "Purchase note '" + id.exercise().value() + "/" + id.number().value()
                + "' is already invoiced in the external ERP");
        this.id = id;
    }

    public PurchaseNoteId id() {
        return id;
    }
}
