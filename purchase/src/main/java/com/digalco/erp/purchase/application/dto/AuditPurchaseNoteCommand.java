package com.digalco.erp.purchase.application.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record AuditPurchaseNoteCommand(
        int exercise,
        int noteNumber,
        String channel,
        LocalDate issueDate,
        int providerCode,
        String paymentMethodCode,
        BigDecimal taxableBase,
        BigDecimal vatAmount,
        BigDecimal totalAmount,
        List<AuditPurchaseNoteLineCommand> lines) {

    // The channel is a rule of the integration and not a parameter of the contract, so the
    // command normalises its absence to the single source of truth of the channel.
    public static final String DEFAULT_CHANNEL = SyncPurchaseNoteCommand.DEFAULT_CHANNEL;

    public AuditPurchaseNoteCommand {
        channel = (channel == null || channel.isBlank()) ? DEFAULT_CHANNEL : channel.trim();
        lines = lines == null ? List.of() : List.copyOf(lines);
    }
}
