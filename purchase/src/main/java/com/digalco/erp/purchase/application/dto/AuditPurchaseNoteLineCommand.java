package com.digalco.erp.purchase.application.dto;

import java.math.BigDecimal;

public record AuditPurchaseNoteLineCommand(
        int lineNumber,
        String productCode,
        BigDecimal quantity,
        BigDecimal unitPrice,
        BigDecimal subtotal,
        String description) {

    public AuditPurchaseNoteLineCommand {
        // Compact constructor intentionally empty. See ADR-007.
    }
}
