/**
 * Thrown when a {@link com.digalco.erp.shared.domain.valueobjects.NumberOfPayments}
 * value object is constructed with a value that does not satisfy its
 * invariants: the {@code value} must be in {@code [1, 999]} (aligned
 * with Wingest's {@code NUMPAG numeric(3,0)} column). The {@code value}
 * payload carries the rejected input for diagnostic logging.
 */
package com.digalco.erp.shared.domain.exception;

public final class InvalidNumberOfPaymentsException extends DomainException {

    private final int value;

    public InvalidNumberOfPaymentsException(int value) {
        super("Invalid number of payments: " + value + " (must be in [1, 999])");
        this.value = value;
    }

    public int value() {
        return value;
    }
}
