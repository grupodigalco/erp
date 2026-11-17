package com.digalco.erp.purchase.note.domain.model.vo;

import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteValueException;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

public record DocumentTotals(Amount taxableBase,
                             Amount taxAmount,
                             Amount withholdingAmount,
                             Amount total,
                             List<VatBreakdownLine> breakdown) {

    private static final BigDecimal ZERO = new BigDecimal("0.00");

    public DocumentTotals {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static DocumentTotals create(Amount taxableBase,
                                        Amount taxAmount,
                                        Amount withholdingAmount,
                                        Amount total,
                                        List<VatBreakdownLine> breakdown) {
        if (taxableBase == null) {
            throw new InvalidPurchaseNoteValueException("taxableBase", null, "must not be null");
        }
        if (taxAmount == null) {
            throw new InvalidPurchaseNoteValueException("taxAmount", null, "must not be null");
        }
        if (withholdingAmount == null) {
            throw new InvalidPurchaseNoteValueException("withholdingAmount", null, "must not be null");
        }
        if (total == null) {
            throw new InvalidPurchaseNoteValueException("total", null, "must not be null");
        }
        // A note without taxable lines has no VAT breakdown, so a null breakdown means "no breakdown".
        List<VatBreakdownLine> lines = breakdown == null ? List.of() : breakdown;
        Currency expected = taxableBase.currency();
        requireCurrency(taxAmount, expected, "taxAmount");
        requireCurrency(withholdingAmount, expected, "withholdingAmount");
        requireCurrency(total, expected, "total");
        for (int index = 0; index < lines.size(); index++) {
            VatBreakdownLine line = lines.get(index);
            if (line == null) {
                throw new InvalidPurchaseNoteValueException("breakdown[" + index + "]", null, "must not be null");
            }
            requireCurrency(line.taxableBase(), expected, "breakdown[" + index + "].taxableBase");
            requireCurrency(line.taxAmount(), expected, "breakdown[" + index + "].taxAmount");
            requireCurrency(line.totalAmount(), expected, "breakdown[" + index + "].totalAmount");
        }
        requireNotNegative(taxableBase, "taxableBase");
        requireNotNegative(taxAmount, "taxAmount");
        requireNotNegative(withholdingAmount, "withholdingAmount");
        requireNotNegative(total, "total");
        BigDecimal baseSum = ZERO;
        BigDecimal taxSum = ZERO;
        for (VatBreakdownLine line : lines) {
            baseSum = baseSum.add(line.taxableBase().value());
            taxSum = taxSum.add(line.taxAmount().value());
        }
        if (taxableBase.value().compareTo(baseSum) != 0) {
            throw new InvalidPurchaseNoteValueException("taxableBase", taxableBase.value().toPlainString(),
                    "does not match the sum of the breakdown taxable bases '" + baseSum.toPlainString() + "'");
        }
        if (taxAmount.value().compareTo(taxSum) != 0) {
            throw new InvalidPurchaseNoteValueException("taxAmount", taxAmount.value().toPlainString(),
                    "does not match the sum of the breakdown tax amounts '" + taxSum.toPlainString() + "'");
        }
        BigDecimal expectedTotal = taxableBase.value().add(taxAmount.value()).subtract(withholdingAmount.value());
        if (total.value().compareTo(expectedTotal) != 0) {
            throw new InvalidPurchaseNoteValueException("total", total.value().toPlainString(),
                    "must equal taxableBase + taxAmount - withholdingAmount = " + expectedTotal.toPlainString());
        }
        return new DocumentTotals(taxableBase, taxAmount, withholdingAmount, total, List.copyOf(lines));
    }

    // A null amount is absent rather than mismatched: the aggregate skips absent amounts before
    // calling this predicate.
    public boolean usesCurrency(Currency currency) {
        return matchesCurrency(taxableBase, currency)
                && matchesCurrency(taxAmount, currency)
                && matchesCurrency(withholdingAmount, currency)
                && matchesCurrency(total, currency)
                && usesBreakdownCurrency(currency);
    }

    // Exact contrast between what Datom sent and what was read back from the ERP.
    public boolean matches(DocumentTotals other) {
        if (other == null) {
            return false;
        }
        if (!matchesAmount(taxableBase, other.taxableBase())
                || !matchesAmount(taxAmount, other.taxAmount())
                || !matchesAmount(withholdingAmount, other.withholdingAmount())
                || !matchesAmount(total, other.total())) {
            return false;
        }
        List<VatBreakdownLine> mine = breakdown == null ? List.of() : breakdown;
        List<VatBreakdownLine> theirs = other.breakdown() == null ? List.of() : other.breakdown();
        if (mine.size() != theirs.size()) {
            return false;
        }
        for (int index = 0; index < mine.size(); index++) {
            if (!matchesLine(mine.get(index), theirs.get(index))) {
                return false;
            }
        }
        return true;
    }

    private boolean usesBreakdownCurrency(Currency currency) {
        if (breakdown == null) {
            return true;
        }
        for (VatBreakdownLine line : breakdown) {
            if (line == null || !line.usesCurrency(currency)) {
                return false;
            }
        }
        return true;
    }

    private static boolean matchesLine(VatBreakdownLine mine, VatBreakdownLine theirs) {
        if (mine == null || theirs == null) {
            return mine == theirs;
        }
        if (!Objects.equals(mine.vatType(), theirs.vatType())) {
            return false;
        }
        if (!matchesRate(mine.percentage(), theirs.percentage())) {
            return false;
        }
        return matchesAmount(mine.taxableBase(), theirs.taxableBase())
                && matchesAmount(mine.taxAmount(), theirs.taxAmount())
                && matchesAmount(mine.totalAmount(), theirs.totalAmount());
    }

    private static boolean matchesRate(VatRate mine, VatRate theirs) {
        if (mine == null || theirs == null) {
            return mine == theirs;
        }
        return mine.value() == null || theirs.value() == null
                ? mine.value() == theirs.value()
                : mine.value().compareTo(theirs.value()) == 0;
    }

    private static boolean matchesAmount(Amount mine, Amount theirs) {
        if (mine == null || theirs == null) {
            return mine == theirs;
        }
        if (!Objects.equals(mine.currency(), theirs.currency())) {
            return false;
        }
        if (mine.value() == null || theirs.value() == null) {
            return mine.value() == theirs.value();
        }
        return mine.value().compareTo(theirs.value()) == 0;
    }

    private static void requireCurrency(Amount amount, Currency expected, String fieldName) {
        if (!Objects.equals(amount.currency(), expected)) {
            throw new InvalidPurchaseNoteValueException(fieldName, String.valueOf(amount.currency()),
                    "must use the currency '" + expected + "' of the document totals");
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
