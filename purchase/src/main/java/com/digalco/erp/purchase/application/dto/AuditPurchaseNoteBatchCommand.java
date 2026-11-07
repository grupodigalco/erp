package com.digalco.erp.purchase.application.dto;

import java.time.LocalDate;
import java.util.List;

public record AuditPurchaseNoteBatchCommand(
        LocalDate startDate,
        LocalDate endDate,
        List<AuditPurchaseNoteCommand> notes) {

    public AuditPurchaseNoteBatchCommand {
        notes = notes == null ? List.of() : List.copyOf(notes);
    }
}
