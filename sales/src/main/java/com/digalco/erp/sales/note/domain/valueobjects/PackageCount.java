package com.digalco.erp.sales.note.domain.valueobjects;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;

public record PackageCount(int value) {

    public PackageCount {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static PackageCount create(int value) {
        if (value <= 0) {
            throw new InvalidSalesNoteValueException("packageCount", String.valueOf(value),
                    "must be greater than 0");
        }
        return new PackageCount(value);
    }
}
