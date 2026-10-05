package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.customer.domain.exception.InvalidGroupCodeException;

public record GroupCode(int value) {

    public GroupCode {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static GroupCode of(Integer code) {
        if (code == null) {
            return null;
        }
        if (code <= 0) {
            throw new InvalidGroupCodeException(code);
        }
        return new GroupCode(code);
    }
}