package com.digalco.erp.purchase.application.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record PurchaseNoteCommand(
        int exercise,
        int noteNumber,
        LocalDate issueDate,
        int providerCode,
        String paymentMethodCode,
        BigDecimal taxableBase,
        BigDecimal vatAmount,
        BigDecimal totalAmount,
        List<PurchaseNoteLineCommand> lines) {

    public PurchaseNoteCommand {
        lines = lines == null ? List.of() : List.copyOf(lines);
    }
}
