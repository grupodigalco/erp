package com.digalco.erp.sales.note.domain.valueobjects;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import com.digalco.erp.shared.domain.valueobjects.quantity.Quantity;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.DecimalScales;
import java.math.BigDecimal;
import java.util.Objects;

public record LineCommercialPricing(Amount unitCost, Amount unitPrice, LineDiscount discount, Amount lineTotal) {

    public LineCommercialPricing {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static LineCommercialPricing create(Amount unitCost, Amount unitPrice, LineDiscount discount,
                                                Quantity quantity) {
        if (unitCost == null) {
            throw new InvalidSalesNoteValueException("pricing.unitCost", null, "must not be null");
        }
        if (unitPrice == null) {
            throw new InvalidSalesNoteValueException("pricing.unitPrice", null, "must not be null");
        }
        if (discount == null) {
            throw new InvalidSalesNoteValueException("pricing.discount", null, "must not be null");
        }
        if (quantity == null) {
            throw new InvalidSalesNoteValueException("pricing.quantity", null, "must not be null");
        }
        requireSameCurrency(unitCost, unitPrice, "pricing.unitCost");
        BigDecimal grossValue = DecimalScales.scale(unitPrice.value().multiply(quantity.value()),
                DecimalScales.MONEY_SCALE);
        if (grossValue.signum() < 0) {
            throw new InvalidSalesNoteValueException("pricing.lineTotal", grossValue.toPlainString(),
                    "must not be negative because a negative line amount is not representable");
        }
        Amount gross = Amount.create(grossValue, unitPrice.currency());
        Amount discountAmount = discount.calculateDiscountAmount(gross);
        BigDecimal lineTotalValue = gross.value().subtract(discountAmount.value());
        if (lineTotalValue.signum() < 0) {
            throw new InvalidSalesNoteValueException("pricing.lineTotal", lineTotalValue.toPlainString(),
                    "the discount exceeds the gross amount of the line");
        }
        return new LineCommercialPricing(unitCost, unitPrice, discount,
                Amount.create(lineTotalValue, unitPrice.currency()));
    }

    private static void requireSameCurrency(Amount unitCost, Amount unitPrice, String fieldName) {
        if (!Objects.equals(unitCost.currency(), unitPrice.currency())) {
            throw new InvalidSalesNoteValueException(fieldName, unitCost.currency().name(),
                    "must use the same currency '" + unitPrice.currency().name() + "' as the unit price");
        }
    }
}
