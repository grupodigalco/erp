package com.digalco.erp.sales.note.application.usecase;

import com.digalco.erp.sales.note.application.dto.SalesNoteAuditBatchRequestDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteDto;
import com.digalco.erp.sales.note.application.mapper.SalesNoteDtoMapper;
import com.digalco.erp.sales.note.application.ports.ErpSalesNoteAuditGateway;
import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import com.digalco.erp.shared.application.audit.AuditSnapshot;
import com.digalco.erp.shared.application.audit.http.AuditBatchResultDto;
import com.digalco.erp.shared.application.audit.http.AuditResultDto;
import com.digalco.erp.shared.application.audit.http.AuditUnexpectedNoteDto;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class AuditSalesNoteBatchUseCase {

    private final SalesNoteAuditor auditor;

    private final SalesNoteDtoMapper mapper;

    private final ErpSalesNoteAuditGateway gateway;

    public AuditSalesNoteBatchUseCase(SalesNoteAuditor auditor, SalesNoteDtoMapper mapper,
                                      ErpSalesNoteAuditGateway gateway) {
        this.auditor = auditor;
        this.mapper = mapper;
        this.gateway = gateway;
    }

    public AuditBatchResultDto execute(SalesNoteAuditBatchRequestDto request) {
        LocalDate from = request.from();
        LocalDate to = request.to();
        if (from.isAfter(to)) {
            throw new InvalidSalesNoteValueException("to", to.toString(),
                    "must not be earlier than 'from' (" + from + ")");
        }

        List<AuditResultDto> results = auditNotes(request.notes());
        List<AuditUnexpectedNoteDto> unexpectedInErp = unexpectedNotes(from, to, results);

        return new AuditBatchResultDto(from, to, results, unexpectedInErp);
    }

    // The batch does not compare anything on its own: it iterates the per-note auditor, so the
    // batch report is the sum of the individual reports.
    private List<AuditResultDto> auditNotes(List<SalesNoteDto> notes) {
        List<AuditResultDto> results = new ArrayList<>(notes.size());
        for (SalesNoteDto dto : notes) {
            results.add(auditor.audit(mapper.toDomain(dto)));
        }
        return results;
    }

    // The only step of the batch: the notes the external ERP holds inside the range and that
    // Datom did not send. Both sides build the key with the adapter, so the keys are compared as
    // they come.
    private List<AuditUnexpectedNoteDto> unexpectedNotes(LocalDate from, LocalDate to,
                                                         List<AuditResultDto> results) {
        Set<String> auditedKeys = new LinkedHashSet<>();
        for (AuditResultDto result : results) {
            auditedKeys.add(result.documentKey());
        }

        List<AuditUnexpectedNoteDto> unexpected = new ArrayList<>();
        for (AuditSnapshot snapshot : gateway.findSnapshotsBetween(from, to)) {
            if (auditedKeys.contains(snapshot.documentKey())) {
                continue;
            }
            unexpected.add(AuditUnexpectedNoteDto.unexpectedInErp(snapshot.documentKey()));
        }
        return unexpected;
    }
}
