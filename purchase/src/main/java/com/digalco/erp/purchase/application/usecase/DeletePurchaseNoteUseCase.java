package com.digalco.erp.purchase.application.usecase;

import com.digalco.erp.purchase.application.dto.DeletePurchaseNoteCommand;
import com.digalco.erp.purchase.application.ports.ErpPurchaseNoteGateway;
import com.digalco.erp.purchase.domain.model.vo.PurchaseNoteId;

public final class DeletePurchaseNoteUseCase {

    private final ErpPurchaseNoteGateway gateway;

    public DeletePurchaseNoteUseCase(ErpPurchaseNoteGateway gateway) {
        this.gateway = gateway;
    }

    public void execute(DeletePurchaseNoteCommand command) {
        PurchaseNoteId id = command.id();
        // The absence of the note is checked first: an absent row carries no invoice number, so
        // the billing state of a note that does not exist is always "not invoiced". A 409 on a
        // note that does not exist would be a misdiagnosis.
        if (!gateway.exists(id)) {
            throw new PurchaseNoteNotFoundException(id.exercise().value(), id.number().value());
        }
        if (gateway.isAlreadyInvoiced(id)) {
            throw new PurchaseNoteAlreadyInvoicedException(id);
        }
        gateway.delete(id);
    }
}
