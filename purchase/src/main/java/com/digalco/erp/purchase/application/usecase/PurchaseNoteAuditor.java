package com.digalco.erp.purchase.application.usecase;

import com.digalco.erp.purchase.application.dto.Discrepancy;
import com.digalco.erp.purchase.application.dto.PurchaseNoteAuditReport;
import com.digalco.erp.purchase.application.ports.ErpPurchaseNoteAuditGateway;
import com.digalco.erp.purchase.domain.model.PurchaseNote;
import com.digalco.erp.shared.application.audit.AuditDiscrepancy;
import com.digalco.erp.shared.application.audit.AuditDiscrepancyCode;
import com.digalco.erp.shared.application.audit.AuditDiscrepancyScope;
import com.digalco.erp.shared.application.audit.AuditDiscrepancySeverity;
import com.digalco.erp.shared.application.audit.AuditSnapshot;
import com.digalco.erp.shared.application.audit.AuditSnapshotComparator;

import java.util.List;
import java.util.Optional;

public final class PurchaseNoteAuditor {

    private final ErpPurchaseNoteAuditGateway gateway;

    public PurchaseNoteAuditor(ErpPurchaseNoteAuditGateway gateway) {
        this.gateway = gateway;
    }

    // The expected snapshot is built first, because the document key lives in it: the key is
    // built by the external ERP adapter, so both sides of a comparison always agree on it.
    public PurchaseNoteAuditReport audit(PurchaseNote note) {
        AuditSnapshot expected = gateway.expectedSnapshot(note);
        Optional<AuditSnapshot> actual = gateway.findSnapshot(note.id().exercise(), note.id().number());
        if (actual.isEmpty()) {
            AuditDiscrepancy missing = new AuditDiscrepancy(
                    expected.documentKey(),
                    AuditDiscrepancyScope.HEADER,
                    null,
                    AuditDiscrepancyCode.NOTE_MISSING_IN_ERP,
                    null,
                    null,
                    null,
                    AuditDiscrepancySeverity.ERROR);
            return new PurchaseNoteAuditReport(expected.documentKey(), List.of(Discrepancy.from(missing)));
        }
        List<Discrepancy> discrepancies = AuditSnapshotComparator.compare(expected, actual.get()).stream()
                .map(Discrepancy::from)
                .toList();
        return new PurchaseNoteAuditReport(expected.documentKey(), discrepancies);
    }
}
