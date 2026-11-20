package com.digalco.erp.sales.note.application.ports;

import com.digalco.erp.shared.application.audit.AuditSnapshot;
import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.valueobjects.SalesNoteId;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ErpSalesNoteAuditGateway {

    // The snapshot of the note as the external ERP would hold it, built with the external
    // ERP's own write rules. The comparison is only exact when both sides are normalized the
    // same way, and those rules belong to the external ERP, not to the application layer.
    AuditSnapshot expectedSnapshot(SalesNote note, PaymentMethodProjection paymentMethod,
                                   PostalCodeProjection postalCode);

    // The snapshot of the note as the external ERP holds it. Empty means the note is not there:
    // it is looked up by its natural key, the channel, the exercise and the number.
    Optional<AuditSnapshot> findSnapshot(SalesNoteId id);

    // The snapshots of the notes the external ERP holds inside a date window, ordered by
    // issue date.
    List<AuditSnapshot> findSnapshotsBetween(LocalDate from, LocalDate to);
}
