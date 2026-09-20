package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidVatRegimeException;

import java.util.regex.Pattern;

/**
 * VAT regime code assigned by Datom to a customer. Source of truth is the
 * VAT Regimes auxiliary table in Datom (see SPEC §"Auxiliary Tables" line 27):
 * the bridge does not synchronise the table itself, but maps Datom codes to
 * the external ERP on save.
 * <p>
 * The code, when present, is exactly two uppercase alphanumeric characters
 * (e.g. {@code "R1"}, {@code "01"}, {@code "AB"}). It is nullable because
 * not every customer has a regime assigned.
 *
 * @param code two-char alphanumeric code, or {@code null} when not assigned.
 * @throws InvalidVatRegimeException when {@code code} is non-null and does
 *         not match {@code [A-Z0-9]{2}}.
 */
public record VatRegime(String code) {

    private static final Pattern VAT_REGIME_PATTERN = Pattern.compile("[A-Z0-9]{2}");

    /**
     * Canonical factory. Accepts {@code null} (no regime assigned) or any
     * string that matches {@code [A-Z0-9]{2}}.
     *
     * @param code candidate VAT regime code
     * @return a new {@code VatRegime} wrapping the code, or {@code null} when
     *         {@code code} is {@code null}
     * @throws InvalidVatRegimeException when {@code code} is non-null and
     *         does not satisfy the pattern
     */
    public static VatRegime of(String code) {
        if (code == null) {
            return null;
        }
        if (!VAT_REGIME_PATTERN.matcher(code).matches()) {
            throw new InvalidVatRegimeException(code);
        }
        return new VatRegime(code);
    }
}