package com.digalco.erp.purchase.infrastructure.erp.wingest.mapper;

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

    // The scale of the quantity column of the line (CANPED).
    public static final int QUANTITY_SCALE = 6;

    // The scale of the discount percentage column (TANDTO). It is a rate, not a monetary amount,
    // so it does not belong to the money scale of ADR-054.
    public static final int DISCOUNT_PERCENTAGE_SCALE = 2;

    private PurchaseNoteDefaults() {
    }
}
