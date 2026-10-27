package com.digalco.erp.shared.domain.valueobjects.temporal;

import com.digalco.erp.shared.domain.exception.DomainException;

public final class InvalidWarrantyDaysException extends DomainException {

    private final int value;
    private final String reason;

    public InvalidWarrantyDaysException(int value, String reason) {
        super("Invalid warranty days '" + value + "': " + reason);
        this.value = value;
        this.reason = reason;
    }

    public int value() {
        return value;
    }

    public String reason() {
        return reason;
    }
}
