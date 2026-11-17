package com.digalco.erp.purchase.note.domain.model.vo;

import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteException;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;

public record LineTaxInfo(ProductVatType vatType, VatRate vatRate) {

    public LineTaxInfo {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static LineTaxInfo create(ProductVatType vatType, VatRate vatRate) {
        if (vatType == null) {
            throw new InvalidPurchaseNoteException("taxInfo.vatType");
        }
        if (vatRate == null) {
            throw new InvalidPurchaseNoteException("taxInfo.vatRate");
        }
        return new LineTaxInfo(vatType, vatRate);
    }
}
