package com.digalco.erp.sales.note.application.ports;

import com.digalco.erp.sales.note.application.usecase.ExternalSalesNoteStatus;
import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.valueobjects.NoteNumber;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;

import java.util.Optional;

public interface ErpSalesNoteGateway {

    // Empty means the note does not exist in the external ERP yet.
    // The note is looked up by its natural key: the channel, the exercise and the number. The
    // billing series is an attribute of the row, never part of its identity.
    Optional<ExternalSalesNoteStatus> findNoteStatus(Exercise exercise, NoteNumber number);

    // The mutators return the note rehydrated from the persisted rows: the caller needs the
    // state that the external ERP really holds, not the state it sent.
    SalesNote create(SalesNote note, PaymentMethodProjection paymentMethod);

    SalesNote update(SalesNote note, PaymentMethodProjection paymentMethod);

    // Removes the note from the external ERP: its lines first, then its header.
    void delete(Exercise exercise, NoteNumber number);
}
