package com.digalco.erp.purchase.application.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record SyncPurchaseNoteCommand(
        int exercise,
        int noteNumber,
        String channel,
        LocalDate issueDate,
        String providerCode,
        String paymentMethodCode,
        BigDecimal taxableBase,
        BigDecimal vatAmount,
        BigDecimal totalAmount,
        List<SyncPurchaseNoteLineCommand> lines) {

    // A purchase delivery note with no channel is a commercial one: "B" is the only channel Wingest
    // holds for purchase notes, so an absent channel must not fail the synchronization.
    public static final String DEFAULT_CHANNEL = "B";

    public SyncPurchaseNoteCommand {
        channel = (channel == null || channel.isBlank()) ? DEFAULT_CHANNEL : channel.trim();
        lines = lines == null ? List.of() : List.copyOf(lines);
    }
}
