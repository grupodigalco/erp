package com.digalco.erp.purchase.application.dto;

import java.math.BigDecimal;

public record SyncPurchaseNoteLineCommand(
        int lineNumber,
        String productCode,
        BigDecimal quantity,
        BigDecimal unitPrice,
        BigDecimal subtotal,
        String description) {

    public SyncPurchaseNoteLineCommand {
        // Compact constructor intentionally empty. See ADR-007.
    }
}
