package com.digalco.erp.purchase.note.domain.model.vo;

import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteValueException;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.DecimalScales;
import com.digalco.erp.shared.domain.valueobjects.quantity.Quantity;
import java.math.BigDecimal;
import java.util.Objects;

public record LineCommercialPricing(Amount unitCost, Amount unitPrice, LineDiscount discount, Amount lineTotal) {

    public LineCommercialPricing {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static LineCommercialPricing create(Amount unitCost, Amount unitPrice, LineDiscount discount,
                                                Quantity quantity) {
        if (unitCost == null) {
            throw new InvalidPurchaseNoteValueException("pricing.unitCost", null, "must not be null");
        }
        if (unitPrice == null) {
            throw new InvalidPurchaseNoteValueException("pricing.unitPrice", null, "must not be null");
        }
        if (discount == null) {
            throw new InvalidPurchaseNoteValueException("pricing.discount", null, "must not be null");
        }
        if (quantity == null) {
            throw new InvalidPurchaseNoteValueException("pricing.quantity", null, "must not be null");
        }
        requireSameCurrency(unitCost, unitPrice, "pricing.unitCost");
        BigDecimal grossValue = DecimalScales.scale(unitPrice.value().multiply(quantity.value()),
                DecimalScales.MONEY_SCALE);
        if (grossValue.signum() < 0) {
            throw new InvalidPurchaseNoteValueException("pricing.lineTotal", grossValue.toPlainString(),
                    "must not be negative because a negative line amount is not representable");
        }
        Amount gross = Amount.create(grossValue, unitPrice.currency());
        Amount discountAmount = discount.calculateDiscountAmount(gross);
        BigDecimal lineTotalValue = gross.value().subtract(discountAmount.value());
        if (lineTotalValue.signum() < 0) {
            throw new InvalidPurchaseNoteValueException("pricing.lineTotal", lineTotalValue.toPlainString(),
                    "the discount exceeds the gross amount of the line");
        }
        return new LineCommercialPricing(unitCost, unitPrice, discount,
                Amount.create(lineTotalValue, unitPrice.currency()));
    }

    private static void requireSameCurrency(Amount unitCost, Amount unitPrice, String fieldName) {
        if (!Objects.equals(unitCost.currency(), unitPrice.currency())) {
            throw new InvalidPurchaseNoteValueException(fieldName, unitCost.currency().name(),
                    "must use the same currency '" + unitPrice.currency().name() + "' as the unit price");
        }
    }
}
