package com.digalco.erp.sales.note.application.usecase;

import com.digalco.erp.sales.note.application.ports.ErpSalesNoteAuditGateway;
import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.shared.application.audit.AuditDiscrepancy;
import com.digalco.erp.shared.application.audit.AuditSnapshot;
import com.digalco.erp.shared.application.audit.AuditSnapshotComparator;
import com.digalco.erp.shared.application.audit.http.AuditResultDto;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import java.util.List;
import java.util.Optional;

public final class SalesNoteAuditor {

    private final ErpSalesNoteAuditGateway gateway;

    private final SalesNotePaymentMethodResolver paymentMethodResolver;

    public SalesNoteAuditor(ErpSalesNoteAuditGateway gateway,
                            SalesNotePaymentMethodResolver paymentMethodResolver) {
        this.gateway = gateway;
        this.paymentMethodResolver = paymentMethodResolver;
    }

    // The expected snapshot is built first, because the document key lives in it: the key is
    // built by the external ERP adapter, so both sides of a comparison always agree on it.
    public AuditResultDto audit(SalesNote note) {
        PaymentMethodProjection paymentMethod = paymentMethodResolver.resolve(note.paymentMethod());
        AuditSnapshot expected = gateway.expectedSnapshot(note, paymentMethod);
        Optional<AuditSnapshot> actual = gateway.findSnapshot(note.id());
        if (actual.isEmpty()) {
            return AuditResultDto.missingInErp(expected.documentKey());
        }
        List<AuditDiscrepancy> discrepancies = AuditSnapshotComparator.compare(expected, actual.get());
        return AuditResultDto.from(expected.documentKey(), discrepancies);
    }
}
