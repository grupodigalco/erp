package com.digalco.erp.sales.note.application.usecase;

import com.digalco.erp.sales.note.application.dto.DiscrepancyCode;
import com.digalco.erp.sales.note.application.dto.DiscrepancyScope;
import com.digalco.erp.sales.note.application.dto.DiscrepancySeverity;
import com.digalco.erp.sales.note.application.dto.SalesNoteAuditResultDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteDiscrepancyDto;
import com.digalco.erp.sales.note.application.ports.ErpSalesNoteAuditGateway;
import com.digalco.erp.sales.note.domain.entities.SalesNote;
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
        SalesNoteAuditSnapshot expected = gateway.expectedSnapshot(note, paymentMethod);
        Optional<SalesNoteAuditSnapshot> actual = gateway.findSnapshot(note.exercise(), note.number());
        if (actual.isEmpty()) {
            return new SalesNoteAuditResultDto(expected.documentKey(), List.of(new SalesNoteDiscrepancyDto(
                    expected.documentKey(),
                    DiscrepancyScope.HEADER,
                    null,
                    DiscrepancyCode.NOTE_MISSING_IN_ERP,
                    null,
                    null,
                    null,
                    DiscrepancySeverity.ERROR)));
        }
        return new SalesNoteAuditResultDto(expected.documentKey(),
                SalesNoteSnapshotComparator.compare(expected, actual.get()));
    }
}
