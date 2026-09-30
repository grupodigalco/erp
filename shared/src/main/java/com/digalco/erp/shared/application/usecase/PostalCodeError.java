package com.digalco.erp.shared.application.usecase;

/**
 * Sealed error hierarchy for the {@code postal-code-lookup} capability
 * (cascading-fallback lookup of a
 * {@link com.digalco.erp.shared.infrastructure.external.projection.PostalCodeProjection}
 * from a country + postal-code pair).
 * <p>
 * Mirrors the {@code ErrorSincronizacion} precedent: three closed variants
 * distinguishing legitimate business outcomes from framework failures.
 * Adding a new variant requires editing this file (sealed interface
 * contract) &mdash; by design.
 *
 * <ul>
 *   <li>{@link NotFound} &mdash; every lookup step returned an empty {@code Optional}.
 *       This is a legitimate business outcome; the postal code really does not exist.</li>
 *   <li>{@link Validation} &mdash; the use case caught a caller-supplied invalid
 *       input that the input validation layer should have rejected (defensive guard).</li>
 * </ul>
 *
 * <p><strong>Note on framework failures</strong>: with the
 * reference-data-projection port (T-C9), the adapter no longer wraps JDBC /
 * JPA exceptions in {@code PostalCodeError.Technical}; they propagate as
 * unchecked exceptions and the HTTP layer handles them. The
 * {@link Technical} variant is therefore unused at the use-case boundary
 * today but kept in the sealed hierarchy so a future port that returns
 * {@code Result} can opt back in without breaking the contract.
 */
public sealed interface PostalCodeError
        permits PostalCodeError.NotFound,
                PostalCodeError.Validation,
                PostalCodeError.Technical {

    /** All three lookup steps returned empty &mdash; the postal code really does not exist. */
    record NotFound() implements PostalCodeError {
    }

    /** Caller-supplied input that the VO layer should have rejected (defensive guard). */
    record Validation(String message) implements PostalCodeError {
    }

    /** Port returned a framework failure; the use case halts the cascade. */
    record Technical(String message) implements PostalCodeError {
    }
}
