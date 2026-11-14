package com.digalco.erp.shared.domain.valueobjects.quantity;

import com.digalco.erp.shared.domain.exception.InvalidValueException;
import com.digalco.erp.shared.domain.valueobjects.money.DecimalScales;

import java.math.BigDecimal;

public record Quantity(BigDecimal value) {

    // The scale of the quantity of a document line: three decimals. It is the shared scale of a
    // line quantity (ADR-054).
    private static final int SCALE = 3;

    public Quantity {
        // Compact constructor intentionally empty. See ADR-007.
    }

    // The quantity is a signed magnitude: a rectifying note carries a negative quantity, so the
    // sign is a property of the document, not of the value. The aggregate owns that invariant
    // (ADR-054).
    public static Quantity create(BigDecimal value) {
        if (value == null) {
            throw new InvalidValueException("quantity", null, "must not be null");
        }
        if (value.signum() == 0) {
            throw new InvalidValueException("quantity", value.toPlainString(), "must not be zero");
        }
        if (value.scale() > SCALE) {
            throw new InvalidValueException("quantity", value.toPlainString(),
                    "more than 3 decimals");
        }
        return new Quantity(DecimalScales.scale(value, SCALE));
    }
}
