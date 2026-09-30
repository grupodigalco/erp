/**
 * Thrown when a {@link com.digalco.erp.shared.domain.valueobjects.PaymentDay}
 * is constructed with a value outside {@code [1, 31]}.
 * <p>
 * The domain invariant is {@code 1 <= value <= 31}; this exception
 * carries the offending value so logs and use-case error mapping can
 * surface it without re-parsing the message.
 */
package com.digalco.erp.shared.domain.exception;

public final class InvalidPaymentDayException extends DomainException {

    private final int value;

    public InvalidPaymentDayException(int value) {
        super("Invalid payment day: " + value + " (must be in [1, 31])");
        this.value = value;
    }

    public int value() {
        return value;
    }
}
