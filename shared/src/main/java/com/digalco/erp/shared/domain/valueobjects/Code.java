package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidCodeException;

public record Code(int value) {

    public Code {
    }

    public static Code create(int value) {
        if (value <= 0) {
            throw new InvalidCodeException(value);
        }
        return new Code(value);
    }
}