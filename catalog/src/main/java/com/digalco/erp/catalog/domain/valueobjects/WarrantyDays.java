package com.digalco.erp.catalog.domain.valueobjects;

import com.digalco.erp.catalog.domain.exception.InvalidWarrantyDaysException;

public record WarrantyDays(int value) {

    public static final int NO_WARRANTY = -1;
    public static final int ZERO = 0;
    public static final int MAX_DAYS = 1826;

    public WarrantyDays {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static WarrantyDays create(int value) {
        if (value < NO_WARRANTY) {
            throw new InvalidWarrantyDaysException(value, "must be greater than or equal to " + NO_WARRANTY);
        }
        if (value > MAX_DAYS) {
            throw new InvalidWarrantyDaysException(value, "must not exceed " + MAX_DAYS + " days");
        }
        return new WarrantyDays(value);
    }

    public boolean hasWarranty() {
        return value >= ZERO;
    }

    public boolean isWithoutWarranty() {
        return value == NO_WARRANTY;
    }
}
