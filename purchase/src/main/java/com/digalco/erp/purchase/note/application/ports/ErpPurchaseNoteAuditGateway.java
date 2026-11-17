package com.digalco.erp.purchase.note.application.ports;

import com.digalco.erp.purchase.note.domain.model.PurchaseNote;
import com.digalco.erp.shared.application.audit.AuditSnapshot;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.domain.valueobjects.fiscal.NoteNumber;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ErpPurchaseNoteAuditGateway {

    // The snapshot of the note as the external ERP would hold it, built with the external
    // ERP's own write rules. The comparison is only exact when both sides are normalized the
    // same way, and those rules belong to the external ERP, not to the application layer.
    AuditSnapshot expectedSnapshot(PurchaseNote note, PaymentMethodProjection paymentMethod);

    // The snapshot of the note as the external ERP holds it. Empty means the note is not there:
    // it is looked up by its natural key, the fixed channel of the external ERP, the exercise and
    // the number.
    Optional<AuditSnapshot> findSnapshot(Exercise exercise, NoteNumber number);

    // The natural keys of the purchase notes the external ERP holds inside a date window, ordered
    // by issue date. Only the key travels out of the adapter: the physical columns of the ERP are
    // never part of the contract of the bridge. Read only: the audit never writes a row and
    // never reserves a counter.
    List<String> findDocumentKeysByDateRange(LocalDate from, LocalDate to);
}
