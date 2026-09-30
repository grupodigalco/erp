package com.digalco.erp.customer.domain.exception;

import com.digalco.erp.shared.domain.exception.DomainException;

import java.math.BigDecimal;

/**
 * Thrown when a {@link com.digalco.erp.customer.domain.valueobjects.CreditRisk}
 * value object is constructed with a value that does not satisfy its
 * invariants: the {@code amount} (when non-null) must be non-negative and
 * have at most 2 decimal places (currency precision).
 * <p>
 * The {@code reason} payload identifies which invariant failed
 * ({@code "negative"} or {@code "scale"}) so the caller can render a
 * targeted error message without parsing the exception text. The
 * {@code value} carries the rejected input for diagnostic logging.
 */
public final class InvalidCreditRiskException extends DomainException {

    private final BigDecimal value;
    private final String reason;

    public InvalidCreditRiskException(BigDecimal value, String reason) {
        super("Invalid credit risk '" + value + "': " + reason);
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
