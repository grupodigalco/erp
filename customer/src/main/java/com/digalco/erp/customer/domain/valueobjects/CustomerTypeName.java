package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.valueobjects.name.InvalidNameException;

public record CustomerTypeName(String value) {

    public CustomerTypeName {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static CustomerTypeName create(String value) {
        // A null customer type is plain absence: the Datom payload may omit the optional
        // business field, and the ERP column falls back to a derived value.
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isBlank()) {
            throw new InvalidNameException("customerType");
        }
        return new CustomerTypeName(trimmed);
    }
}
