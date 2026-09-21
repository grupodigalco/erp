package com.digalco.erp.shared.domain.valueobjects;

import java.util.Objects;

/**
 * Read-only projection of one {@code poblacio} row: postal code, population
 * (city), province, and ISO 3166-1 country code. Returned by
 * {@code PoblacionRepository} adapters when the cascading-fallback lookup
 * resolves to a row.
 * <p>
 * Lives in {@code domain.valueobjects/}, NOT {@code domain.entities/} — it is
 * a value object, not an aggregate root. No invariants beyond
 * {@code requireNonNull} on the four components (enforced by the compact
 * constructor so {@code new Poblacion(...)} with any null field throws
 * {@code NullPointerException}).
 * <p>
 * <strong>Pure domain layer</strong>: no Spring, no JPA, no Jakarta
 * annotations.
 *
 * @param codpos    postal code (non-null)
 * @param poblacion city / town name (non-null)
 * @param provincia province name (non-null)
 * @param pais      ISO 3166-1 country code (non-null)
 */
public record Poblacion(PostalCode codpos, String poblacion, String provincia, Pais pais) {

    public Poblacion {
        Objects.requireNonNull(codpos, "codpos must not be null");
        Objects.requireNonNull(poblacion, "poblacion must not be null");
        Objects.requireNonNull(provincia, "provincia must not be null");
        Objects.requireNonNull(pais, "pais must not be null");
    }
}
