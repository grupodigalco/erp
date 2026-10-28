package com.digalco.erp.sales.note.domain.valueobjects;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;

public record LineNumber(int value) implements Comparable<LineNumber> {

    public LineNumber {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static LineNumber create(int value) {
        if (value <= 0) {
            throw new InvalidSalesNoteValueException("lineNumber", String.valueOf(value),
                    "must be greater than 0");
        }
        return new LineNumber(value);
    }

    @Override
    public int compareTo(LineNumber other) {
        return Integer.compare(value, other.value);
    }
}
