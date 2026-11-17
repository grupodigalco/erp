package com.digalco.erp.purchase.note.domain.model.vo;

import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteValueException;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import java.math.BigDecimal;
import java.util.Objects;

public record VatBreakdownLine(ProductVatType vatType,
                                VatRate percentage,
                                Amount taxableBase,
                                Amount taxAmount,
                                Amount totalAmount) {

    public VatBreakdownLine {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static VatBreakdownLine create(ProductVatType vatType,
                                          VatRate percentage,
                                          Amount taxableBase,
                                          Amount taxAmount,
                                          Amount totalAmount) {
        if (vatType == null) {
            throw new InvalidPurchaseNoteValueException("vatType", null, "must not be null");
        }
        if (percentage == null) {
            throw new InvalidPurchaseNoteValueException("percentage", null, "must not be null");
        }
        if (taxableBase == null) {
            throw new InvalidPurchaseNoteValueException("taxableBase", null, "must not be null");
        }
        if (taxAmount == null) {
            throw new InvalidPurchaseNoteValueException("taxAmount", null, "must not be null");
        }
        if (totalAmount == null) {
            throw new InvalidPurchaseNoteValueException("totalAmount", null, "must not be null");
        }
        Currency expected = taxableBase.currency();
        requireCurrency(taxAmount, expected, "taxAmount");
        requireCurrency(totalAmount, expected, "totalAmount");
        requireNotNegative(taxableBase, "taxableBase");
        requireNotNegative(taxAmount, "taxAmount");
        requireNotNegative(totalAmount, "totalAmount");
        if (taxableBase.value().signum() == 0 && taxAmount.value().signum() == 0) {
            throw new InvalidPurchaseNoteValueException("taxableBase", taxableBase.value().toPlainString(),
                    "a breakdown line with no taxable base and no tax amount is not allowed");
        }
        BigDecimal expectedTotal = taxableBase.value().add(taxAmount.value());
        if (totalAmount.value().compareTo(expectedTotal) != 0) {
            throw new InvalidPurchaseNoteValueException("totalAmount", totalAmount.value().toPlainString(),
                    "must equal taxableBase + taxAmount = " + expectedTotal.toPlainString());
        }
        return new VatBreakdownLine(vatType, percentage, taxableBase, taxAmount, totalAmount);
    }

    // A null amount is absent rather than mismatched: the aggregate skips absent amounts before
    // calling this predicate.
    public boolean usesCurrency(Currency currency) {
        return matchesCurrency(taxableBase, currency)
                && matchesCurrency(taxAmount, currency)
                && matchesCurrency(totalAmount, currency);
    }

    private static void requireCurrency(Amount amount, Currency expected, String fieldName) {
        if (!Objects.equals(amount.currency(), expected)) {
            throw new InvalidPurchaseNoteValueException(fieldName, String.valueOf(amount.currency()),
                    "must use the currency '" + expected + "' of the breakdown line");
        }
    }

    private static void requireNotNegative(Amount amount, String fieldName) {
        if (amount.value().signum() < 0) {
            throw new InvalidPurchaseNoteValueException(fieldName, amount.value().toPlainString(), "negative");
        }
    }

    private static boolean matchesCurrency(Amount amount, Currency currency) {
        return amount == null || Objects.equals(amount.currency(), currency);
    }
}
