package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidVatNumberException;

/**
 * Carrier for an opaque VAT string scoped to a {@link CountryCode}. The
 * bridge performs NO format validation (per ADR-006 §3.2): any non-null
 * {@code (countryCode, value)} pair is accepted and passed through to
 * Wingest, which is the authoritative gatekeeper for VAT validity. Null
 * arguments are the only failure mode (they signal caller-side bugs,
 * not data validation).
 *
 * <p>The argument is named {@code code} (a {@link CountryCode}), not
 * {@code country} (a {@link Country}), per ADR-011: VatNumber is the
 * minimal carrier and does not need the human-readable name. The
 * caller ({@code CustomerIdentification.country}) still carries the
 * composite {@link Country} for round-trip and traceability.</p>
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #create(CountryCode, String)} — validated, for DTO → Domain.
 *       Rejects {@code null} on either argument.</li>
 *   <li>{@code new VatNumber(code, value)} — unvalidated, for Entity →
 *       Domain. The canonical constructor accepts any pair, including
 *       {@code null} on either side. See ADR-007.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO.</p>
 *
 * @param code  the issuing country code (alpha-2)
 * @param value the VAT string (verbatim, no format validation)
 */
public record VatNumber(CountryCode code, String value) {

    public VatNumber {
        // Compact constructor intentionally empty. See ADR-007.
    }

    /**
     * Validated creation from external input (DTO → Domain).
     *
     * @param code  the issuing country code (non-null)
     * @param value the VAT string (verbatim, non-null)
     * @return a new {@code VatNumber}
     * @throws InvalidVatNumberException if either argument is {@code null}
     */
    public static VatNumber create(CountryCode code, String value) {
        if (code == null || value == null) {
            throw new InvalidVatNumberException();
        }
        return new VatNumber(code, value);
    }
}