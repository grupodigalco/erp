package com.digalco.erp.shared.domain.valueobjects.address;

import com.digalco.erp.shared.domain.valueobjects.name.InvalidNameException;

public record Province(String value) {

    public Province {
    }

    public static Province create(String value) {
        if (value == null || value.isBlank()) {
            throw new InvalidNameException("province");
        }
        return new Province(value);
    }
}