package com.digalco.erp.sales.note.application.usecase;

import com.digalco.erp.sales.note.application.ports.ErpSalesNoteGateway;
import com.digalco.erp.sales.note.domain.valueobjects.NoteNumber;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;

import java.util.Optional;

public final class DeleteSalesNoteUseCase {

    private final ErpSalesNoteGateway gateway;

    public DeleteSalesNoteUseCase(ErpSalesNoteGateway gateway) {
        this.gateway = gateway;
    }

    public void execute(Exercise exercise, NoteNumber number) {
        Optional<ExternalSalesNoteStatus> status = gateway.findNoteStatus(exercise, number);
        // The absence of the note is checked first: an unknown note is a 404, and only a note
        // that really exists can be reported as invoiced.
        if (status.isEmpty()) {
            throw new SalesNoteNotFoundException(exercise.value(), number.value());
        }
        if (status.get().invoiced()) {
            throw SalesNoteAlreadyInvoicedException.forNoteWithoutSeries(exercise.value(), number.value());
        }
        gateway.delete(exercise, number);
    }
}
