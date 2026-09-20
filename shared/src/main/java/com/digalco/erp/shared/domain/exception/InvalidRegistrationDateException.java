/**
 * Thrown when a {@link com.digalco.erp.customer.domain.valueobjects.RegistrationDate}
 * is constructed with a value strictly in the future.
 * <p>
 * The {@code reason} payload identifies which invariant failed (always
 * {@code "in the future"} today, but kept as a field so future
 * invariants — e.g. {@code "too far in the past"} — can be added
 * without changing the exception class).
 * <p>
 * The {@code value} carries the rejected input for diagnostic logging.
 */
package com.digalco.erp.shared.domain.exception;

import java.time.LocalDateTime;

public final class InvalidRegistrationDateException extends DomainException {

    private final LocalDateTime value;
    private final String reason;

    public InvalidRegistrationDateException(LocalDateTime value, String reason) {
        super("Invalid registration date '" + value + "': " + reason);
        this.value = value;
        this.reason = reason;
    }

    public LocalDateTime value() {
        return value;
    }

    public String reason() {
        return reason;
    }
}