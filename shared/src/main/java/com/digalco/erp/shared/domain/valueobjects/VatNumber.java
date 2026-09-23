package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidVatNumberException;

/**
 * Carrier for an opaque VAT string scoped to a {@link Country}. The bridge
 * performs NO format validation (per ADR-006 §3.2): any non-null
 * {@code (country, value)} pair is accepted and passed through to Wingest,
 * which is the authoritative gatekeeper for VAT validity. Null arguments are
 * the only failure mode (they signal caller-side bugs, not data validation).
 * <p>
 * Construction is via the static {@link #of(Country, String)} factory so a
 * {@code null}-check is explicit; the record constructor itself does NOT
 * null-check (a record constructor's null-checks would duplicate the
 * factory's contract).
 *
 * @param country the issuing country (non-null)
 * @param value   the VAT string (verbatim, non-null, no format validation)
 */
public record VatNumber(Country country, String value) {

    /**
     * Build a {@code VatNumber} carrying the supplied country and value
     * without any format validation. Returns silently for any non-null
     * pair.
     *
     * @param country the issuing country (non-null)
     * @param value   the VAT string (verbatim, non-null)
     * @return a new {@code VatNumber}
     * @throws InvalidVatNumberException if either argument is {@code null}
     */
    public static VatNumber of(Country country, String value) {
        if (country == null || value == null) {
            throw new InvalidVatNumberException();
        }
        return new VatNumber(country, value);
    }
}