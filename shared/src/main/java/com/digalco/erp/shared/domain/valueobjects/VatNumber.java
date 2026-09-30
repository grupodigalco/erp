package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidVatNumberException;

/**
 * Carrier for an opaque VAT string scoped to a {@link Country}. The bridge
 * performs NO format validation (per ADR-006 §3.2): any non-null
 * {@code (country, value)} pair is accepted and passed through to Wingest,
 * which is the authoritative gatekeeper for VAT validity. Null arguments are
 * the only failure mode (they signal caller-side bugs, not data validation).
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #create(Country, String)} — validated, for DTO → Domain.
 *       Rejects {@code null} on either argument.</li>
 *   <li>{@code new VatNumber(country, value)} — unvalidated, for
 *       Entity → Domain. The canonical constructor accepts any pair,
 *       including {@code null} on either side. See ADR-007.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO.</p>
 *
 * @param country the issuing country
 * @param value   the VAT string (verbatim, no format validation)
 */
public record VatNumber(Country country, String value) {

    public VatNumber {
        // Compact constructor intentionally empty. See ADR-007.
    }

    /**
     * Validated creation from external input (DTO → Domain).
     *
     * @param country the issuing country (non-null)
     * @param value   the VAT string (verbatim, non-null)
     * @return a new {@code VatNumber}
     * @throws InvalidVatNumberException if either argument is {@code null}
     */
    public static VatNumber create(Country country, String value) {
        if (country == null || value == null) {
            throw new InvalidVatNumberException();
        }
        return new VatNumber(country, value);
    }
}