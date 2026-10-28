package com.digalco.erp.sales.note.domain.valueobjects;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;

public record LineTaxInfo(ProductVatType vatType, VatRate vatRate) {

    public LineTaxInfo {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static LineTaxInfo create(ProductVatType vatType, VatRate vatRate) {
        if (vatType == null) {
            throw new InvalidSalesNoteException("taxInfo.vatType");
        }
        if (vatRate == null) {
            throw new InvalidSalesNoteException("taxInfo.vatRate");
        }
        return new LineTaxInfo(vatType, vatRate);
    }
}
