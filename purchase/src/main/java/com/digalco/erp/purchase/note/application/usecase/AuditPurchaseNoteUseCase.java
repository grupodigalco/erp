package com.digalco.erp.purchase.note.application.usecase;

import com.digalco.erp.purchase.note.application.dto.PurchaseNoteDto;
import com.digalco.erp.purchase.note.application.mapper.PurchaseNoteDtoMapper;
import com.digalco.erp.purchase.note.domain.model.PurchaseNote;
import com.digalco.erp.shared.application.audit.http.AuditResultDto;

public final class AuditPurchaseNoteUseCase {

    private final PurchaseNoteAuditor auditor;

    private final PurchaseNoteDtoMapper mapper;

    public AuditPurchaseNoteUseCase(PurchaseNoteAuditor auditor, PurchaseNoteDtoMapper mapper) {
        this.auditor = auditor;
        this.mapper = mapper;
    }

    public AuditResultDto execute(PurchaseNoteDto dto) {
        // The audit builds the note through the bypass path: a note whose invariants do not hold
        // is a discrepancy to report, never a payload to reject.
        PurchaseNote note = mapper.toDomain(dto, PurchaseNoteDtoMapper.Construction.BYPASS);
        return auditor.audit(note);
    }
}
