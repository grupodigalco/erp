package com.digalco.erp.shared.domain.valueobjects.line;

import com.digalco.erp.shared.domain.exception.InvalidValueException;

public record LineNumber(int value) implements Comparable<LineNumber> {

    public LineNumber {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static LineNumber create(int value) {
        if (value <= 0) {
            throw new InvalidValueException("lineNumber", String.valueOf(value),
                    "must be greater than 0");
        }
        return new LineNumber(value);
    }

    @Override
    public int compareTo(LineNumber other) {
        return Integer.compare(value, other.value);
    }
}
