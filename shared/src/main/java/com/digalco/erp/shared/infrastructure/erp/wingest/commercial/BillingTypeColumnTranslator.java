package com.digalco.erp.shared.infrastructure.erp.wingest.commercial;

import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;

import java.util.Locale;

public final class BillingTypeColumnTranslator {

    private BillingTypeColumnTranslator() {
    }

    public static String toColumn(BillingType billingType) {
        return switch (billingType) {
            case DAILY     -> "DI";
            case WEEKLY    -> "SE";
            case MONTHLY   -> "ME";
            case DEPOSIT30 -> "D3";
        };
    }

    // The read path reverses the very same correspondence, so the column codes stay owned by a
    // single place and the round trip never drifts apart.
    public static BillingType toDomain(String column) {
        if (column == null) {
            return CommercialReadDefaults.DEFAULT_BILLING_TYPE;
        }
        return switch (column.trim().toUpperCase(Locale.ROOT)) {
            case "DI" -> BillingType.DAILY;
            case "SE" -> BillingType.WEEKLY;
            case "ME" -> BillingType.MONTHLY;
            case "D3" -> BillingType.DEPOSIT30;
            default -> CommercialReadDefaults.DEFAULT_BILLING_TYPE;
        };
    }
}
