package com.digalco.erp.shared.domain.valueobjects;

import java.util.Objects;

/**
 * Read-only projection of one {@code poblacio} row: postal code, population
 * (city), province, and ISO 3166-1 country code. Returned by
 * {@code PostalCodeRepository} adapters when the cascading-fallback lookup
 * resolves to a row.
 * <p>
 * Lives in {@code domain.valueobjects/}, NOT {@code domain.entities/} &mdash; it is
 * a value object, not an aggregate root. No invariants beyond
 * {@code requireNonNull} on the four components (enforced by the compact
 * constructor so {@code new PostalCodeEntry(...)} with any null field throws
 * {@code NullPointerException}).
 * <p>
 * <strong>Pure domain layer</strong>: no Spring, no JPA, no Jakarta
 * annotations.
 *
 * @param postalCode postal code (non-null)
 * @param city       city / town name (non-null)
 * @param province   province name (non-null)
 * @param country    ISO 3166-1 country code (non-null)
 */
public record PostalCodeEntry(PostalCode postalCode, String city, String province, Country country) {

    public PostalCodeEntry {
        Objects.requireNonNull(postalCode, "postalCode must not be null");
        Objects.requireNonNull(city, "city must not be null");
        Objects.requireNonNull(province, "province must not be null");
        Objects.requireNonNull(country, "country must not be null");
    }
}
