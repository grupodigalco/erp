package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidCountryException;
import com.digalco.erp.shared.domain.exception.InvalidNameException;

/**
 * Composite country value object: ISO 3166-1 alpha-2 code + human-readable
 * name. Used for billing, fiscal, and address identity — anywhere the
 * caller needs the country as a self-describing reference, not just an
 * opaque identifier.
 *
 * <p>The alpha-2 {@link CountryCode} is a separate leaf VO. This composite
 * carries the {@code CountryCode} plus the {@code name} string for
 * round-trip with Datom (the bridge does NOT interpret the name; Datom
 * supplies it as a label).</p>
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #create(String, String)} — validated, for DTO → Domain.
 *       Builds the {@link CountryCode} via its validated factory and
 *       rejects a {@code null} or blank {@code name}.</li>
 *   <li>{@link #create(CountryCode, String)} — validated, same semantics
 *       but accepts an already-built {@link CountryCode} (the inner VO's
 *       invariants are the caller's; this factory only validates
 *       {@code name}).</li>
 *   <li>{@code new Country(code, name)} — unvalidated, for Entity → Domain.
 *       The canonical constructor accepts any combination including
 *       {@code null} on any field. See ADR-007.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO.</p>
 *
 * @param code the alpha-2 country code
 * @param name the human-readable country name (mandatory non-blank)
 */
public record Country(CountryCode code, String name) {

    public Country {
        // Compact constructor intentionally empty. See ADR-007.
    }

    /**
     * Validated creation from external input (DTO → Domain). Builds the
     * inner {@link CountryCode} via its validated factory and validates
     * {@code name}.
     *
     * @param code the country code (validated as alpha-2; trimmed + upper-cased)
     * @param name the country name (non-null, non-blank)
     * @return a new {@code Country}
     * @throws InvalidCountryException when {@code code} is malformed
     * @throws InvalidNameException when {@code name} is {@code null} or blank
     */
    public static Country create(String code, String name) {
        return create(CountryCode.create(code), name);
    }

    /**
     * Validated creation with a pre-built {@link CountryCode}.
     *
     * @param code the country code (non-null; invariant already enforced)
     * @param name the country name (non-null, non-blank)
     * @return a new {@code Country}
     * @throws InvalidCountryException when {@code name} is {@code null} or blank
     */
    public static Country create(CountryCode code, String name) {
        if (name == null || name.isBlank()) {
            throw new InvalidNameException("country.name");
        }
        return new Country(code, name);
    }
}