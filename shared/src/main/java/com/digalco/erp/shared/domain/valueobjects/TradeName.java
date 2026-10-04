package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidNameException;

public record TradeName(String value) {

    public TradeName {
    }

    public static TradeName create(String value) {
        if (value == null || value.isBlank()) {
            throw new InvalidNameException("tradeName");
        }
        return new TradeName(value);
    }
}
