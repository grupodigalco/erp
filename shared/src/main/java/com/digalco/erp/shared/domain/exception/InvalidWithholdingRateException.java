/**
 * Thrown when a {@link com.digalco.erp.shared.domain.valueobjects.WithholdingRate}
 * value object is constructed with a value that does not satisfy its
 * invariants: the {@code value} (when non-null) must satisfy
 * {@code 0 ≤ value ≤ 100} and have at most 2 decimal places.
 * <p>
 * The {@code reason} payload identifies which invariant failed
 * ({@code "negative"}, {@code "above 100"}, or {@code "more than 2 decimals"})
 * so the caller can render a targeted error message without parsing
 * the exception text. The {@code value} carries the rejected input
 * for diagnostic logging.
 */
package com.digalco.erp.shared.domain.exception;

import java.math.BigDecimal;

public final class InvalidWithholdingRateException extends DomainException {

    private final BigDecimal value;
    private final String reason;

    public InvalidWithholdingRateException(BigDecimal value, String reason) {
        super("Invalid withholding rate '" + value + "': " + reason);
        this.value = value;
        this.reason = reason;
    }

    public BigDecimal value() {
        return value;
    }

    public String reason() {
        return reason;
    }
}