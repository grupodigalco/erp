package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidNameException;

/**
 * Province / state name within a postal address ({@code "A Coruña"},
 * {@code "Madrid"}, {@code "València"}, etc.). Verbatim from upstream —
 * no {@code trim()}, no normalisation.
 *
 * <p>The province travels in the wire format of {@code CustomerAddressDto}
 * — Datom is the source of truth (per the user's call-site rule: the
 * domain must not be coupled to the Wingest ERP's postal-code lookup).
 * The bridge carries the value verbatim from Datom to the domain
 * aggregate; downstream ERPs either persist it as a separate column
 * (SQLpyme and others that follow this convention) or fold it into a
 * postal-code-derived shape (Wingest's {@code poblacio.PROV} column).</p>
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #create(String)} — validated, for DTO → Domain. Throws
 *       {@link InvalidNameException} on {@code null} or blank.</li>
 *   <li>{@code new Province(value)} — unvalidated, for Entity → Domain.
 *       Legacy rows that pre-date the non-blank rule must still load;
 *       this seam is what makes that possible. The canonical
 *       constructor is intentionally empty.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO. See ADR-007.</p>
 *
 * @param value the province name (verbatim)
 */
public record Province(String value) {

    public Province {
        // Compact constructor intentionally empty.
        //
        // Validation is the responsibility of create(). Direct
        // construction via `new Province(value)` is the bypass used by
        // Entity → Domain mappers reading historical rows from the
        // ERP Externo. Trimming/normalisation, if needed at read time,
        // is the mapper's job (see ADR-007 §3.2).
    }

    /**
     * Validated creation from external input (DTO → Domain).
     *
     * @param value the province name (verbatim, non-null, non-blank)
     * @return a new {@code Province}
     * @throws InvalidNameException when {@code value} is {@code null} or blank
     */
    public static Province create(String value) {
        if (value == null || value.isBlank()) {
            throw new InvalidNameException("province");
        }
        return new Province(value);
    }
}