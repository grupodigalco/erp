package com.digalco.erp.sales.note.domain.valueobjects;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import com.digalco.erp.shared.domain.valueobjects.money.DecimalScales;

import java.math.BigDecimal;

public record Quantity(BigDecimal value) {

    // The scale of a sales note quantity: three decimals. It is the scale of this module and it is
    // not the scale of the purchase note quantity, which is six (ADR-054).
    private static final int SCALE = 3;

    public Quantity {
        // Compact constructor intentionally empty. See ADR-007.
    }

    // The quantity is a signed magnitude: a rectifying note carries a negative quantity, so the
    // sign is a property of the document, not of the value. The aggregate owns that invariant
    // (ADR-054).
    public static Quantity create(BigDecimal value) {
        if (value == null) {
            throw new InvalidSalesNoteValueException("quantity", null, "must not be null");
        }
        if (value.signum() == 0) {
            throw new InvalidSalesNoteValueException("quantity", value.toPlainString(), "must not be zero");
        }
        if (value.scale() > SCALE) {
            throw new InvalidSalesNoteValueException("quantity", value.toPlainString(),
                    "more than 3 decimals");
        }
        return new Quantity(DecimalScales.scale(value, SCALE));
    }
}
