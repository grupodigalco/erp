package com.digalco.erp.purchase.infrastructure.erp.wingest.mapper;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class PurchaseNoteDefaults {

    // The channel is the fixed Wingest document-type discriminator of a purchase note. It is a
    // rule of the integration, not a parameter and not a configurable property.
    public static final String CHANNEL = "B";

    // Columns without a source in the domain keep the values fixed by the statement.
    public static final String USER_CODE = "TML";
    public static final String COMMUNICATION_FLAG = "0";

    // The billing series of the main series of Wingest: the purchase header has no series of its
    // own yet, so the main series is the one the bridge writes.
    public static final int SERFAC_MAIN = 1;

    // Truncation cap of the description column of the line.
    public static final int DESMOD_MAX = 100;

    public static final int AMOUNT_SCALE = 6;
    public static final int QUANTITY_SCALE = 6;
    public static final int DISCOUNT_SCALE = 2;

    private PurchaseNoteDefaults() {
    }

    public static BigDecimal scale(BigDecimal value, int scale) {
        if (value == null) {
            return null;
        }
        return value.setScale(scale, RoundingMode.HALF_UP);
    }

    public static BigDecimal zero(int scale) {
        return BigDecimal.ZERO.setScale(scale);
    }
}
