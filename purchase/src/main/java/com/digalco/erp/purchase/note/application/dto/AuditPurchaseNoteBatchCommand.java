package com.digalco.erp.purchase.note.application.dto;

import java.time.LocalDate;
import java.util.List;

public record AuditPurchaseNoteBatchCommand(
        LocalDate from,
        LocalDate to,
        List<PurchaseNoteDto> notes) {

    public AuditPurchaseNoteBatchCommand {
        notes = notes == null ? List.of() : List.copyOf(notes);
    }
}
