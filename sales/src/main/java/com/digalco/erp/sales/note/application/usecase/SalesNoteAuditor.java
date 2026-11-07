package com.digalco.erp.sales.note.application.usecase;

import com.digalco.erp.sales.note.application.dto.SalesNoteAuditResultDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteDiscrepancyDto;
import com.digalco.erp.sales.note.application.ports.ErpSalesNoteAuditGateway;
import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.shared.application.audit.AuditDiscrepancy;
import com.digalco.erp.shared.application.audit.AuditDiscrepancyCode;
import com.digalco.erp.shared.application.audit.AuditDiscrepancyScope;
import com.digalco.erp.shared.application.audit.AuditDiscrepancySeverity;
import com.digalco.erp.shared.application.audit.AuditSnapshot;
import com.digalco.erp.shared.application.audit.AuditSnapshotComparator;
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
    public SalesNoteAuditResultDto audit(SalesNote note) {
        PaymentMethodProjection paymentMethod = paymentMethodResolver.resolve(note.paymentMethod());
        AuditSnapshot expected = gateway.expectedSnapshot(note, paymentMethod);
        Optional<AuditSnapshot> actual = gateway.findSnapshot(note.exercise(), note.number());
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
            return new SalesNoteAuditResultDto(expected.documentKey(), List.of(SalesNoteDiscrepancyDto.from(missing)));
        }
        List<SalesNoteDiscrepancyDto> discrepancies = AuditSnapshotComparator.compare(expected, actual.get()).stream()
                .map(SalesNoteDiscrepancyDto::from)
                .toList();
        return new SalesNoteAuditResultDto(expected.documentKey(), discrepancies);
    }
}
