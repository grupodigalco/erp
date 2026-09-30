package com.digalco.erp.shared.domain.exception;

/**
 * Thrown when a {@link com.digalco.erp.shared.domain.valueobjects.PaymentDays}
 * value object is constructed with a list that does not satisfy its
 * invariants: every element must be a day-of-month in {@code [1, 31]}, the
 * list must be non-null and non-empty, and duplicates are rejected.
 * <p>
 * The {@code reason} payload identifies which invariant failed
 * ({@code "null"}, {@code "empty"}, {@code "outOfRange:<day>"} or
 * {@code "duplicate:<day>"}) so the caller can render a targeted error
 * message without parsing the exception text.
 */
public final class InvalidPaymentDaysException extends DomainException {

    private final String reason;

    public InvalidPaymentDaysException(String reason) {
        super("Invalid payment days: " + reason);
        this.reason = reason;
    }

    public String reason() {
        return reason;
    }
}
