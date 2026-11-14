package com.digalco.erp.purchase.application.usecase;

import com.digalco.erp.purchase.application.dto.PurchaseNoteCommand;
import com.digalco.erp.purchase.application.mapper.PurchaseNoteCommandMapper;
import com.digalco.erp.purchase.domain.model.PurchaseNote;
import com.digalco.erp.shared.application.audit.http.AuditResultDto;

public final class AuditPurchaseNoteUseCase {

    private final PurchaseNoteAuditor auditor;

    public AuditPurchaseNoteUseCase(PurchaseNoteAuditor auditor) {
        this.auditor = auditor;
    }

    public AuditResultDto execute(PurchaseNoteCommand command) {
        // The audit builds the note through the bypass path: a note whose invariants do not hold
        // is a discrepancy to report, never a payload to reject.
        PurchaseNote note = PurchaseNoteCommandMapper.toDomain(command,
                PurchaseNoteCommandMapper.Construction.BYPASS);
        return auditor.audit(note);
    }
}
