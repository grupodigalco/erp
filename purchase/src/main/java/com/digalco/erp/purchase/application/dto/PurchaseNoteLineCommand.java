package com.digalco.erp.purchase.application.dto;

import java.math.BigDecimal;

public record PurchaseNoteLineCommand(
        int lineNumber,
        String productCode,
        BigDecimal quantity,
        BigDecimal unitPrice,
        BigDecimal subtotal,
        String description) {

    public PurchaseNoteLineCommand {
        // Compact constructor intentionally empty. See ADR-007.
    }
}
