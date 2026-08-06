/**
 * Thrown when a {@link com.digalco.erp.shared.domain.valueobjects.Code} is
 * constructed with a non-positive {@code value}.
 * <p>
 * The domain invariant is {@code value > 0}; this exception carries the
 * offending value so logs and use-case error mapping can surface it without
 * re-parsing the message.
 */
package com.digalco.erp.shared.domain.exception;

public final class InvalidCodeException extends DomainException {

    private final int value;

    public InvalidCodeException(int value) {
        super("Invalid code value: " + value + " (must be > 0)");
        this.value = value;
    }

    public int value() {
        return value;
    }
}
