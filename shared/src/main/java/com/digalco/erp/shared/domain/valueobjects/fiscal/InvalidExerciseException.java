package com.digalco.erp.shared.domain.valueobjects.fiscal;

import com.digalco.erp.shared.domain.exception.DomainException;

public final class InvalidExerciseException extends DomainException {

    private final int value;

    private final String reason;

    public InvalidExerciseException(int value, String reason) {
        super("Invalid exercise '" + value + "': " + reason);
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
