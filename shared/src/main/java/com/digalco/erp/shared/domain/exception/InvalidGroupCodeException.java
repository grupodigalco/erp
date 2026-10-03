/**
 * Thrown when a {@link com.digalco.erp.customer.domain.valueobjects.GroupCode}
 * is constructed with a non-positive {@code value}.
 * <p>
 * The domain invariant is {@code value > 0}; this exception carries the
 * offending value so logs and use-case error mapping can surface it without
 * re-parsing the message.
 */
package com.digalco.erp.shared.domain.exception;

public final class InvalidGroupCodeException extends DomainException {

    private final int value;

    public InvalidGroupCodeException(int value) {
        super("Invalid group code value: " + value + " (must be > 0)");
        this.value = value;
    }

    public int value() {
        return value;
    }
}