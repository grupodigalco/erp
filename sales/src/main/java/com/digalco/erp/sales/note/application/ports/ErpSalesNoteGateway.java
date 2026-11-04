package com.digalco.erp.sales.note.application.ports;

import com.digalco.erp.sales.note.application.usecase.ExternalSalesNoteStatus;
import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.valueobjects.BillingSeries;
import com.digalco.erp.sales.note.domain.valueobjects.NoteNumber;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;

import java.util.Optional;

public interface ErpSalesNoteGateway {

    // Empty means the note does not exist in the external ERP yet.
    Optional<ExternalSalesNoteStatus> findNoteStatus(Exercise exercise, BillingSeries series, NoteNumber number);

    // The mutators return the note rehydrated from the persisted rows: the caller needs the
    // state that the external ERP really holds, not the state it sent.
    SalesNote create(SalesNote note, PaymentMethodProjection paymentMethod);

    SalesNote update(SalesNote note, PaymentMethodProjection paymentMethod);
}
