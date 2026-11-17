package com.digalco.erp.purchase.note.application.usecase;

import com.digalco.erp.purchase.note.application.dto.AuditPurchaseNoteBatchCommand;
import com.digalco.erp.purchase.note.application.dto.PurchaseNoteDto;
import com.digalco.erp.purchase.note.application.mapper.PurchaseNoteDtoMapper;
import com.digalco.erp.purchase.note.application.ports.ErpPurchaseNoteAuditGateway;
import com.digalco.erp.shared.application.audit.http.AuditBatchResultDto;
import com.digalco.erp.shared.application.audit.http.AuditResultDto;
import com.digalco.erp.shared.application.audit.http.AuditUnexpectedNoteDto;
import com.digalco.erp.shared.domain.exception.InvalidValueException;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class AuditPurchaseNoteBatchUseCase {

    private final PurchaseNoteAuditor auditor;

    private final ErpPurchaseNoteAuditGateway gateway;

    private final PurchaseNoteDtoMapper mapper;

    public AuditPurchaseNoteBatchUseCase(PurchaseNoteAuditor auditor, ErpPurchaseNoteAuditGateway gateway,
                                         PurchaseNoteDtoMapper mapper) {
        this.auditor = auditor;
        this.gateway = gateway;
        this.mapper = mapper;
    }

    public AuditBatchResultDto execute(AuditPurchaseNoteBatchCommand command) {
        // The window is validated before the ERP is consulted: an inverted range is a malformed
        // payload, and the ERP must not be read for a request that can never be answered.
        if (command.from() == null) {
            throw new InvalidValueException("auditBatch.from", null, "must not be null");
        }
        if (command.to() == null) {
            throw new InvalidValueException("auditBatch.to", null, "must not be null");
        }
        if (command.from().isAfter(command.to())) {
            throw new InvalidValueException("auditBatch.to", command.to().toString(),
                    "must not be earlier than 'from' '" + command.from() + "'");
        }

        List<AuditResultDto> results = auditNotes(command.notes());
        List<AuditUnexpectedNoteDto> unexpected = unexpectedNotes(command, results);

        return new AuditBatchResultDto(command.from(), command.to(), results, unexpected);
    }

    // The batch does not compare anything on its own: it iterates the per note auditor, so the
    // batch report is the sum of the individual reports.
    private List<AuditResultDto> auditNotes(List<PurchaseNoteDto> notes) {
        List<AuditResultDto> results = new ArrayList<>(notes.size());
        for (PurchaseNoteDto note : notes) {
            results.add(auditor.audit(mapper.toDomain(note, PurchaseNoteDtoMapper.Construction.BYPASS)));
        }
        return results;
    }

    // The only step the batch adds: the notes the external ERP holds inside the range and that
    // Datom did not send. The comparison is by document key, because the same number in another
    // exercise is another document.
    private List<AuditUnexpectedNoteDto> unexpectedNotes(AuditPurchaseNoteBatchCommand command,
                                                         List<AuditResultDto> results) {
        Set<String> auditedKeys = new LinkedHashSet<>();
        for (AuditResultDto result : results) {
            auditedKeys.add(result.documentKey());
        }

        List<AuditUnexpectedNoteDto> unexpected = new ArrayList<>();
        for (String documentKey : gateway.findDocumentKeysByDateRange(command.from(), command.to())) {
            if (auditedKeys.contains(documentKey)) {
                continue;
            }
            unexpected.add(AuditUnexpectedNoteDto.unexpectedInErp(documentKey));
        }
        return unexpected;
    }
}
