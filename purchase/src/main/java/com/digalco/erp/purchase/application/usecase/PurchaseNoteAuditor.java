package com.digalco.erp.purchase.application.usecase;

import com.digalco.erp.purchase.application.ports.ErpPurchaseNoteAuditGateway;
import com.digalco.erp.purchase.domain.model.PurchaseNote;
import com.digalco.erp.shared.application.audit.AuditDiscrepancy;
import com.digalco.erp.shared.application.audit.AuditSnapshot;
import com.digalco.erp.shared.application.audit.AuditSnapshotComparator;
import com.digalco.erp.shared.application.audit.http.AuditResultDto;

import java.util.List;
import java.util.Optional;

public final class PurchaseNoteAuditor {

    private final ErpPurchaseNoteAuditGateway gateway;

    public PurchaseNoteAuditor(ErpPurchaseNoteAuditGateway gateway) {
        this.gateway = gateway;
    }

    // The expected snapshot is built first, because the document key lives in it: the key is
    // built by the external ERP adapter, so both sides of a comparison always agree on it.
    public AuditResultDto audit(PurchaseNote note) {
        AuditSnapshot expected = gateway.expectedSnapshot(note);
        Optional<AuditSnapshot> actual = gateway.findSnapshot(note.id().exercise(), note.id().number());
        if (actual.isEmpty()) {
            return AuditResultDto.missingInErp(expected.documentKey());
        }
        List<AuditDiscrepancy> discrepancies = AuditSnapshotComparator.compare(expected, actual.get());
        return AuditResultDto.from(expected.documentKey(), discrepancies);
    }
}
