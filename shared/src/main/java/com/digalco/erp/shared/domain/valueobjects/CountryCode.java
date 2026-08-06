/**
 * Country codes supported by the domain for VAT validation and address data.
 * <p>
 * Adding a new country requires:
 * <ol>
 *   <li>A new enum constant below.</li>
 *   <li>A matching entry in {@link VatNumber#PATTERNS} (regex pattern).</li>
 * </ol>
 * <strong>No other source file needs to change.</strong> The
 * {@code VatNumber} factory looks up the pattern by enum constant; both the
 * enum and its pattern live in the same domain layer and evolve together.
 *
 * @see com.digalco.erp.shared.domain.valueobjects.VatNumber
 */
package com.digalco.erp.shared.domain.valueobjects;

public enum CountryCode {
    /** Spain — NIF (8 digits + letter), CIF (letter + 8 digits), NIE (letter + 7 digits + letter). */
    ES,
    /** Portugal — 9-digit NIF (first digit encodes entity type; not validated at this layer). */
    PT
}
