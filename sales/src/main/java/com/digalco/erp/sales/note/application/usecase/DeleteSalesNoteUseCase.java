package com.digalco.erp.sales.note.application.usecase;

import com.digalco.erp.sales.note.application.ports.ErpSalesNoteGateway;
import com.digalco.erp.sales.note.domain.valueobjects.SalesNoteId;

import java.util.Optional;

public final class DeleteSalesNoteUseCase {

    private final ErpSalesNoteGateway gateway;

    public DeleteSalesNoteUseCase(ErpSalesNoteGateway gateway) {
        this.gateway = gateway;
    }

    public void execute(SalesNoteId id) {
        Optional<ExternalSalesNoteStatus> status = gateway.findNoteStatus(id);
        // The absence of the note is checked first: an unknown note is a 404, and only a note
        // that really exists can be reported as invoiced.
        if (status.isEmpty()) {
            throw new SalesNoteNotFoundException(id.exercise().value(), id.number().value());
        }
        if (status.get().invoiced()) {
            throw new SalesNoteAlreadyInvoicedException(id);
        }
        gateway.delete(id);
    }
}
