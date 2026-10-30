package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class SalesNoteDefaults {

    // The channel is the fixed Wingest document-type discriminator of a delivery note. It is a
    // rule of the integration, not a parameter and not a configurable property (D1).
    public static final String CHANNEL = "B";

    // Columns without a source in the domain keep the values fixed by the statement (D6).
    public static final int OPERATOR_CODE = 21;
    public static final int REPRESENTATIVE_CODE = 4;
    public static final String USER_CODE = "TML";
    public static final String COMMUNICATION_FLAG = "0";

    // Truncation caps of the header columns (D12, skill truncation-policy).
    public static final int SUPED_MAX = 30;
    public static final int TIPPOR_MAX = 75;
    public static final int TRACKING_MAX = 15;
    public static final int WEBTRACKING_MAX = 50;
    public static final int CODPOSENV_MAX = 10;

    // Truncation caps of the line columns (D12, skill truncation-policy).
    public static final int NUMPEDCLI_MAX = 30;
    public static final int DESMOD_MAX = 50;

    public static final int AMOUNT_SCALE = 6;
    public static final int TAX_RATE_SCALE = 3;
    public static final int WITHHOLDING_RATE_SCALE = 2;
    // The exchange rate column of the header is numeric(19,8).
    public static final int EXCHANGE_RATE_SCALE = 8;

    private SalesNoteDefaults() {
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
