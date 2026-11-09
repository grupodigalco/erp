package com.digalco.erp.purchase.application.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record SyncPurchaseNoteCommand(
        int exercise,
        int noteNumber,
        LocalDate issueDate,
        int providerCode,
        String paymentMethodCode,
        BigDecimal taxableBase,
        BigDecimal vatAmount,
        BigDecimal totalAmount,
        List<SyncPurchaseNoteLineCommand> lines) {

    public SyncPurchaseNoteCommand {
        lines = lines == null ? List.of() : List.copyOf(lines);
    }
}
