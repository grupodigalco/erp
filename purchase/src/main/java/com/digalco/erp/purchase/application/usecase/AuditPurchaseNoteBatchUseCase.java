package com.digalco.erp.purchase.application.usecase;

import com.digalco.erp.purchase.application.dto.AuditPurchaseNoteBatchCommand;
import com.digalco.erp.purchase.application.error.InvalidAuditBatchRangeException;
import com.digalco.erp.purchase.application.dto.PurchaseNoteCommand;
import com.digalco.erp.purchase.application.dto.PurchaseNoteAuditReport;
import com.digalco.erp.purchase.application.dto.PurchaseNoteBatchAuditReport;
import com.digalco.erp.purchase.application.dto.PurchaseNoteHeader;
import com.digalco.erp.purchase.application.dto.UnexpectedPurchaseNote;
import com.digalco.erp.purchase.application.mapper.PurchaseNoteCommandMapper;
import com.digalco.erp.purchase.application.ports.ErpPurchaseNoteAuditGateway;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class AuditPurchaseNoteBatchUseCase {

    private final PurchaseNoteAuditor auditor;

    private final ErpPurchaseNoteAuditGateway gateway;

    public AuditPurchaseNoteBatchUseCase(PurchaseNoteAuditor auditor, ErpPurchaseNoteAuditGateway gateway) {
        this.auditor = auditor;
        this.gateway = gateway;
    }

    public PurchaseNoteBatchAuditReport execute(AuditPurchaseNoteBatchCommand command) {
        // The window is validated before the ERP is consulted: an inverted range is a malformed
        // payload, and the ERP must not be read for a request that can never be answered.
        if (command.startDate() == null) {
            throw new InvalidAuditBatchRangeException("batch audit start date must not be null");
        }
        if (command.endDate() == null) {
            throw new InvalidAuditBatchRangeException("batch audit end date must not be null");
        }
        if (command.startDate().isAfter(command.endDate())) {
            throw new InvalidAuditBatchRangeException("batch audit end date must not be earlier than the start date");
        }

        List<PurchaseNoteAuditReport> reports = auditNotes(command.notes());
        List<UnexpectedPurchaseNote> unexpected = unexpectedNotes(command, reports);

        return new PurchaseNoteBatchAuditReport(command.startDate(), command.endDate(), reports, unexpected);
    }

    // The batch does not compare anything on its own: it iterates the per note auditor, so the
    // batch report is the sum of the individual reports.
    private List<PurchaseNoteAuditReport> auditNotes(List<PurchaseNoteCommand> notes) {
        List<PurchaseNoteAuditReport> reports = new ArrayList<>(notes.size());
        for (PurchaseNoteCommand note : notes) {
            reports.add(auditor.audit(PurchaseNoteCommandMapper.toDomain(note, PurchaseNoteCommandMapper.Construction.BYPASS)));
        }
        return reports;
    }

    // The only step the batch adds: the notes the external ERP holds inside the range and that
    // Datom did not send. The comparison is by document key, because the same number in another
    // exercise is another document.
    private List<UnexpectedPurchaseNote> unexpectedNotes(AuditPurchaseNoteBatchCommand command,
                                                         List<PurchaseNoteAuditReport> reports) {
        Set<String> auditedKeys = new LinkedHashSet<>();
        for (PurchaseNoteAuditReport report : reports) {
            auditedKeys.add(report.documentKey());
        }

        List<UnexpectedPurchaseNote> unexpected = new ArrayList<>();
        for (PurchaseNoteHeader header : gateway.findByDateRange(command.startDate(), command.endDate())) {
            if (auditedKeys.contains(header.documentKey())) {
                continue;
            }
            unexpected.add(UnexpectedPurchaseNote.from(header));
        }
        return unexpected;
    }
}
