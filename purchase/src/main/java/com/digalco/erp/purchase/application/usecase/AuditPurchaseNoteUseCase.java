package com.digalco.erp.purchase.application.usecase;

import com.digalco.erp.purchase.application.dto.AuditPurchaseNoteCommand;
import com.digalco.erp.purchase.application.dto.PurchaseNoteAuditReport;
import com.digalco.erp.purchase.application.mapper.PurchaseNoteCommandMapper;
import com.digalco.erp.purchase.domain.model.PurchaseNote;

public final class AuditPurchaseNoteUseCase {

    private final PurchaseNoteAuditor auditor;

    public AuditPurchaseNoteUseCase(PurchaseNoteAuditor auditor) {
        this.auditor = auditor;
    }

    public PurchaseNoteAuditReport execute(AuditPurchaseNoteCommand command) {
        PurchaseNote note = PurchaseNoteCommandMapper.toDomain(command);
        return auditor.audit(note);
    }
}
