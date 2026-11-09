package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.customer.domain.exception.InvalidGroupCodeException;

public record GroupCode(int value) {

    public GroupCode {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static GroupCode create(Integer code) {
        // A null group code is plain absence: the customer belongs to no group.
        if (code == null) {
            return null;
        }
        if (code <= 0) {
            throw new InvalidGroupCodeException(code);
        }
        return new GroupCode(code);
    }
}
