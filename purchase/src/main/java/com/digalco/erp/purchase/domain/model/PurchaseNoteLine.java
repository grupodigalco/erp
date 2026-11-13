package com.digalco.erp.purchase.domain.model;

import com.digalco.erp.purchase.domain.exception.InvalidPurchaseNoteValueException;
import com.digalco.erp.purchase.domain.model.vo.MonetaryAmount;
import com.digalco.erp.purchase.domain.model.vo.Quantity;

public record PurchaseNoteLine(int lineNumber, String productCode, Quantity quantity, MonetaryAmount unitPrice,
                               MonetaryAmount taxableAmount, String description) {

    public PurchaseNoteLine {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static PurchaseNoteLine create(int lineNumber, String productCode, Quantity quantity, MonetaryAmount unitPrice,
                                          MonetaryAmount taxableAmount, String description) {
        if (lineNumber <= 0) {
            throw new InvalidPurchaseNoteValueException("line number must be greater than 0");
        }
        if (productCode == null || productCode.isBlank()) {
            throw new InvalidPurchaseNoteValueException("product code must not be blank");
        }
        if (quantity == null) {
            throw new InvalidPurchaseNoteValueException("quantity must not be null");
        }
        if (unitPrice == null) {
            throw new InvalidPurchaseNoteValueException("unit price must not be null");
        }
        if (taxableAmount == null) {
            throw new InvalidPurchaseNoteValueException("taxable amount must not be null");
        }
        return new PurchaseNoteLine(lineNumber, productCode.trim(), quantity, unitPrice, taxableAmount, description);
    }
}
