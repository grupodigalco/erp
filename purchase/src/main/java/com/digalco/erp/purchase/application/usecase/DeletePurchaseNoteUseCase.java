package com.digalco.erp.purchase.application.usecase;

import com.digalco.erp.purchase.application.dto.DeletePurchaseNoteCommand;
import com.digalco.erp.purchase.application.error.PurchaseNoteDeleteError;
import com.digalco.erp.purchase.application.ports.ErpPurchaseNoteGateway;
import com.digalco.erp.purchase.domain.model.vo.PurchaseNoteId;
import com.digalco.erp.shared.result.Result;

public final class DeletePurchaseNoteUseCase {

    private final ErpPurchaseNoteGateway gateway;

    public DeletePurchaseNoteUseCase(ErpPurchaseNoteGateway gateway) {
        this.gateway = gateway;
    }

    public Result<Void, PurchaseNoteDeleteError> execute(DeletePurchaseNoteCommand command) {
        PurchaseNoteId id = command.id();
        // The absence of the note is checked first: an absent row carries no invoice number, so
        // the billing state of a note that does not exist is always "not invoiced". A 409 on a
        // note that does not exist would be a misdiagnosis.
        if (!gateway.exists(id)) {
            return new Result.Error<>(new PurchaseNoteDeleteError.NotFound(id));
        }
        if (gateway.isAlreadyInvoiced(id)) {
            return new Result.Error<>(new PurchaseNoteDeleteError.AlreadyInvoiced(id));
        }
        gateway.delete(id);
        return new Result.Ok<Void, PurchaseNoteDeleteError>(null);
    }
}
