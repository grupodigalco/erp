package com.digalco.erp.purchase.note.domain.model.vo;

import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteException;
import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteValueException;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public record DocumentVatRates(Map<ProductVatType, VatRate> rates) {

    public DocumentVatRates {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static DocumentVatRates create(Map<ProductVatType, VatRate> rates) {
        if (rates == null) {
            throw new InvalidPurchaseNoteException("documentVatRates");
        }
        Map<ProductVatType, VatRate> copy = new LinkedHashMap<>();
        for (Map.Entry<ProductVatType, VatRate> entry : rates.entrySet()) {
            if (entry.getKey() == null) {
                throw new InvalidPurchaseNoteValueException("documentVatRates", null,
                        "vat category must not be null");
            }
            if (entry.getValue() == null) {
                throw new InvalidPurchaseNoteValueException("documentVatRates", entry.getKey().name(),
                        "rate must not be null");
            }
            copy.put(entry.getKey(), entry.getValue());
        }
        return new DocumentVatRates(Collections.unmodifiableMap(copy));
    }

    public Optional<VatRate> findRate(ProductVatType vatType) {
        if (vatType == null || rates == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(rates.get(vatType));
    }
}
