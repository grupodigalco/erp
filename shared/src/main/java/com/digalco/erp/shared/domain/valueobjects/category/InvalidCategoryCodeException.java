package com.digalco.erp.shared.domain.valueobjects.category;

import com.digalco.erp.shared.domain.exception.DomainException;

public final class InvalidCategoryCodeException extends DomainException {

    private final String value;

    private final String reason;

    public InvalidCategoryCodeException(String value, String reason) {
        super("Invalid category code '" + value + "': " + reason);
        this.value = value;
        this.reason = reason;
    }

    public String value() {
        return value;
    }

    public String reason() {
        return reason;
    }
}
