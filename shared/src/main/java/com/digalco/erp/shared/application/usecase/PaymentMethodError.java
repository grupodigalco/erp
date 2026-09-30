package com.digalco.erp.shared.application.usecase;

/**
 * Sealed error hierarchy for the {@code payment-method-lookup} capability
 * (single-step lookup of a
 * {@link com.digalco.erp.shared.infrastructure.external.projection.PaymentMethodProjection}
 * from a payment-method name).
 * <p>
 * Mirrors the {@link PostalCodeError} precedent (T-C9 of
 * {@code wingest_postal_codes}): three closed variants distinguishing
 * legitimate business outcomes from framework failures. Adding a new
 * variant requires editing this file (sealed interface contract) &mdash;
 * by design.
 *
 * <ul>
 *   <li>{@link NotFound} &mdash; the single lookup step returned an
 *       empty {@code Optional}. This is a legitimate business outcome;
 *       the payment-method name really does not exist in the external
 *       ERP's reference table. Carries the requested {@code name} so
 *       the HTTP layer can surface it in the diagnostic message
 *       (REQ-PML-2).</li>
 *   <li>{@link Validation} &mdash; the use case caught a caller-supplied
 *       {@code null} or blank input that the input validation layer
 *       should have rejected (defensive guard; REQ-PML-10).</li>
 * </ul>
 *
 * <p><strong>Note on framework failures</strong>: with the
 * reference-data-projection port (REQ-PML-5), the adapter does NOT
 * wrap JDBC / JPA exceptions in {@code PaymentMethodError.Technical};
 * they propagate as unchecked exceptions and the HTTP layer handles
 * them. The {@link Technical} variant is therefore unused at the
 * use-case boundary today but kept in the sealed hierarchy so a
 * future port that returns {@code Result} can opt back in without
 * breaking the contract &mdash; mirrors ADR-005 "Why ports do NOT
 * wrap reference-data reads in {@code Result<T, E>}" (T-C9 of
 * {@code wingest_postal_codes}).
 */
public sealed interface PaymentMethodError
        permits PaymentMethodError.NotFound,
                PaymentMethodError.Validation,
                PaymentMethodError.Technical {

    /**
     * Lookup returned empty &mdash; the payment-method name really does
     * not exist in the {@code forpag} reference table. Legitimate
     * business outcome, NOT a technical failure.
     *
     * @param name the requested payment-method name (verbatim, carries
     *             through from the use-case input for the diagnostic
     *             message)
     */
    record NotFound(String name) implements PaymentMethodError {
    }

    /**
     * Caller-supplied input that the VO layer should have rejected
     * (defensive guard against {@code null} / blank).
     *
     * @param message human-readable validation message (non-null)
     */
    record Validation(String message) implements PaymentMethodError {
    }

    /**
     * Port returned a framework failure (reserved for future ports
     * that opt back into {@code Result}-wrapped semantics).
     * Unused at the use-case boundary today; kept for sealed-contract
     * symmetry.
     *
     * @param message human-readable technical message (non-null)
     */
    record Technical(String message) implements PaymentMethodError {
    }
}