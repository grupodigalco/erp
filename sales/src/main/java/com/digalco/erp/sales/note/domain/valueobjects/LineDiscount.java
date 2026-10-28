package com.digalco.erp.sales.note.domain.valueobjects;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

public record LineDiscount(LineDiscountKind kind, List<BigDecimal> percentageSteps, Amount fixedAmount) {

    public enum LineDiscountKind {
        NONE,
        PERCENTAGE_CASCADE,
        FIXED_AMOUNT
    }

    private static final int SCALE = 2;

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    public LineDiscount {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static LineDiscount none() {
        return new LineDiscount(LineDiscountKind.NONE, List.of(), null);
    }

    public static LineDiscount percentageCascade(List<BigDecimal> percentages) {
        if (percentages == null || percentages.isEmpty()) {
            throw new InvalidSalesNoteValueException("discount.percentageSteps", null, "must not be empty");
        }
        for (BigDecimal percentage : percentages) {
            if (percentage == null) {
                throw new InvalidSalesNoteValueException("discount.percentageSteps", null, "must not be null");
            }
            if (percentage.signum() <= 0 || percentage.compareTo(HUNDRED) > 0) {
                throw new InvalidSalesNoteValueException("discount.percentageSteps",
                        percentage.toPlainString(), "must be between 0 and 100");
            }
            if (percentage.scale() > SCALE) {
                throw new InvalidSalesNoteValueException("discount.percentageSteps",
                        percentage.toPlainString(), "more than 2 decimals");
            }
        }
        return new LineDiscount(LineDiscountKind.PERCENTAGE_CASCADE, List.copyOf(percentages), null);
    }

    public static LineDiscount fixedAmount(Amount amount) {
        if (amount == null) {
            throw new InvalidSalesNoteValueException("discount.fixedAmount", null, "must not be null");
        }
        return new LineDiscount(LineDiscountKind.FIXED_AMOUNT, List.of(), amount);
    }

    public Amount calculateDiscountAmount(Amount grossAmount) {
        if (grossAmount == null) {
            throw new InvalidSalesNoteValueException("discount", null, "must not be null");
        }
        Currency currency = grossAmount.currency();
        return switch (kind) {
            case NONE -> Amount.create(BigDecimal.ZERO.setScale(SCALE), currency);
            case FIXED_AMOUNT -> fixedAmountInCurrency(currency);
            case PERCENTAGE_CASCADE -> cascadeAmount(grossAmount);
        };
    }

    public String expression() {
        return switch (kind) {
            case NONE -> "";
            case PERCENTAGE_CASCADE -> cascadeExpression();
            case FIXED_AMOUNT -> fixedAmount.value().toPlainString() + " " + fixedAmount.currency().name();
        };
    }

    private Amount fixedAmountInCurrency(Currency currency) {
        if (!fixedAmount.currency().equals(currency)) {
            throw new InvalidSalesNoteValueException("discount.fixedAmount",
                    fixedAmount.currency().name(),
                    "must use the same currency '" + currency.name() + "' as the gross amount");
        }
        return fixedAmount;
    }

    // Each step discounts the amount that is left after the previous step, so a 10% + 5% cascade
    // over 100.00 discounts 14.50 and leaves 85.50.
    private Amount cascadeAmount(Amount grossAmount) {
        BigDecimal remaining = grossAmount.value();
        BigDecimal discounted = BigDecimal.ZERO.setScale(SCALE);
        for (BigDecimal step : percentageSteps) {
            BigDecimal stepDiscount = remaining.multiply(step)
                    .divide(HUNDRED, SCALE, RoundingMode.HALF_UP);
            remaining = remaining.subtract(stepDiscount);
            discounted = discounted.add(stepDiscount);
        }
        return Amount.create(discounted.setScale(SCALE, RoundingMode.HALF_UP), grossAmount.currency());
    }

    private String cascadeExpression() {
        StringBuilder expression = new StringBuilder();
        for (BigDecimal step : percentageSteps) {
            if (expression.length() > 0) {
                expression.append('+');
            }
            expression.append(step.stripTrailingZeros().toPlainString()).append('%');
        }
        return expression.toString();
    }
}
