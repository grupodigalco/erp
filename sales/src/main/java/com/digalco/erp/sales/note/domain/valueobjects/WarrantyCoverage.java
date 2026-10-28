package com.digalco.erp.sales.note.domain.valueobjects;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;

public record WarrantyCoverage(WarrantyType type, int days) {

    public WarrantyCoverage {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static WarrantyCoverage none() {
        return create(WarrantyType.NONE, 0);
    }

    public static WarrantyCoverage standard(int days) {
        return create(WarrantyType.STANDARD, days);
    }

    public static WarrantyCoverage returnPeriod(int days) {
        return create(WarrantyType.RETURN_PERIOD, days);
    }

    public static WarrantyCoverage extended(int days) {
        return create(WarrantyType.EXTENDED, days);
    }

    public static WarrantyCoverage inSitu(int days) {
        return create(WarrantyType.IN_SITU, days);
    }

    public static WarrantyCoverage create(WarrantyType type, int days) {
        if (type == null) {
            throw new InvalidSalesNoteException("warranty.type");
        }
        if (days < 0) {
            throw new InvalidSalesNoteValueException("warranty.days", String.valueOf(days),
                    "must not be negative");
        }
        if (type == WarrantyType.NONE && days != 0) {
            throw new InvalidSalesNoteValueException("warranty.days", String.valueOf(days),
                    "must be zero when the warranty type is NONE");
        }
        return new WarrantyCoverage(type, days);
    }
}
