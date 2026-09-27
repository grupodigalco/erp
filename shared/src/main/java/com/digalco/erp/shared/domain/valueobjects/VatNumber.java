package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidVatNumberException;

/**
 * Carrier for an opaque VAT string scoped to a {@link Country}. The bridge
 * performs NO format validation (per ADR-006 §3.2): any non-null
 * {@code (country, value)} pair is accepted and passed through to Wingest,
 * which is the authoritative gatekeeper for VAT validity. Null arguments are
 * the only failure mode (they signal caller-side bugs, not data validation).
 * <p>
 * Construction is via the static {@link #create(Country, String)} factory.
 * The canonical constructor enforces the same null contract as the factory;
 * the factory is reserved as a seam to add normalization or registration
 * logic later without breaking existing call sites.
 *
 * @param country the issuing country (non-null)
 * @param value   the VAT string (verbatim, non-null, no format validation)
 */
public record VatNumber(Country country, String value) {

    public VatNumber {
        if (country == null || value == null) {
            throw new InvalidVatNumberException();
        }
    }

    /**
     * Factory mirroring the canonical record constructor. Returns silently
     * for any non-null pair.
     *
     * @param country the issuing country (non-null)
     * @param value   the VAT string (verbatim, non-null)
     * @return a new {@code VatNumber}
     * @throws InvalidVatNumberException if either argument is {@code null}
     */
    public static VatNumber create(Country country, String value) {
        return new VatNumber(country, value);
    }
}
