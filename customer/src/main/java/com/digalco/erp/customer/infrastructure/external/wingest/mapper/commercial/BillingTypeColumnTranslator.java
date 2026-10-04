package com.digalco.erp.customer.infrastructure.external.wingest.mapper.commercial;

import com.digalco.erp.shared.domain.valueobjects.BillingType;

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
}