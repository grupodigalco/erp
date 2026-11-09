package com.digalco.erp.shared.domain.valueobjects.money;

import java.math.BigDecimal;
import java.math.RoundingMode;

// The single owner of the decimal policy of the bridge (ADR-054). It is a policy, not a value
// object: it holds no state and it is consumed by the domain of shared, sales and purchase.
//
// Two scales live here and they are NOT the same thing:
//   - MONEY_SCALE is the domain scale of a monetary amount: two decimals.
//   - COLUMN_SCALE is the physical scale of the numeric(19,6) columns of Wingest: six decimals.
// The domain scale is what a monetary amount carries; the column scale is what the ERP column
// stores. Mixing them is the mistake this class prevents.
public final class DecimalScales {

    // The domain scale of a monetary amount.
    public static final int MONEY_SCALE = 2;

    // The physical scale of the numeric(19,6) columns of Wingest.
    public static final int COLUMN_SCALE = 6;

    // The single rounding mode of the bridge.
    public static final RoundingMode ROUNDING_MODE = RoundingMode.HALF_UP;

    private DecimalScales() {
    }

    // A null value stays null: an absent amount is not a zero.
    public static BigDecimal scale(BigDecimal value, int scale) {
        if (value == null) {
            return null;
        }
        return value.setScale(scale, ROUNDING_MODE);
    }

    public static BigDecimal zero(int scale) {
        return BigDecimal.ZERO.setScale(scale);
    }
}
