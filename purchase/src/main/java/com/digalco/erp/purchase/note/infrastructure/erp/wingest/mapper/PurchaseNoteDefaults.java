package com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper;

public final class PurchaseNoteDefaults {

    // The channel is the fixed Wingest document-type discriminator of a purchase note. It is a
    // rule of the integration, not a parameter and not a configurable property.
    public static final String CHANNEL = "B";

    // Columns without a source in the domain keep the values fixed by the statement.
    public static final String USER_CODE = "TML";
    public static final String COMMUNICATION_FLAG = "0";

    // Truncation cap of the description column of the line.
    public static final int DESMOD_MAX = 100;

    // Truncation caps of the header columns (skill truncation-policy).
    public static final int SUPED_MAX = 50;
    public static final int TIPPOR_MAX = 75;
    public static final int TRACKING_MAX = 30;

    // The scale of the quantity column of the line (CANPED). It is the physical scale of the
    // column, not the domain scale of the quantity (ADR-054).
    public static final int QUANTITY_SCALE = 6;

    // The scale of the discount percentage column (TANDTO). It is a rate, not a monetary amount,
    // so it does not belong to the money scale of ADR-054.
    public static final int DISCOUNT_PERCENTAGE_SCALE = 2;

    // The scale of the VAT rate columns (TPCIVA*): a rate, not a monetary amount.
    public static final int TAX_RATE_SCALE = 3;

    // The scale of the withholding rate column (TANIRPF): a rate, not a monetary amount.
    public static final int WITHHOLDING_RATE_SCALE = 2;

    // The exchange rate column of the header is numeric(19,8).
    public static final int EXCHANGE_RATE_SCALE = 8;

    // The scale of the weight columns (PESO): the domain weight keeps three decimals.
    public static final int WEIGHT_SCALE = 3;

    private PurchaseNoteDefaults() {
    }
}
