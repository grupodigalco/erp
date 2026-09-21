package com.digalco.erp.shared.application.usecase;

/**
 * Sealed error hierarchy for the {@code postal-code-lookup} capability
 * (cascading-fallback lookup of a {@link com.digalco.erp.shared.domain.valueobjects.Poblacion}
 * from a country + postal-code pair).
 * <p>
 * Mirrors the {@code ErrorSincronizacion} precedent: three closed variants
 * distinguishing legitimate business outcomes from framework failures.
 * Adding a new variant requires editing this file (sealed interface
 * contract) — by design.
 *
 * <ul>
 *   <li>{@link NotFound} — every lookup step returned an empty {@code Optional}.
 *       This is a legitimate business outcome; the postal code really does not exist.</li>
 *   <li>{@link ValidationError} — the use case caught a caller-supplied invalid
 *       input that the VO layer should have rejected (defensive guard).</li>
 *   <li>{@link TechnicalError} — the port returned a framework failure
 *       ({@code DataAccessException}, JDBC timeout, etc.). The use case
 *       propagates this without cascading past the failure.</li>
 * </ul>
 */
public sealed interface ErrorPostalCode
        permits ErrorPostalCode.NotFound,
                ErrorPostalCode.ValidationError,
                ErrorPostalCode.TechnicalError {

    /** All three lookup steps returned empty — the postal code really does not exist. */
    record NotFound() implements ErrorPostalCode {
    }

    /** Caller-supplied input that the VO layer should have rejected (defensive guard). */
    record ValidationError(String message) implements ErrorPostalCode {
    }

    /** Port returned a framework failure; the use case halts the cascade. */
    record TechnicalError(String message) implements ErrorPostalCode {
    }
}
