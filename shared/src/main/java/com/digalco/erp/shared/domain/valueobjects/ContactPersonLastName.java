package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidNameException;

/**
 * Last name of the contact person for a customer or supplier.
 * Verbatim from upstream — no {@code trim()}, no normalisation. Blank
 * is allowed: some contacts have no last name.
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #create(String)} — validated, for DTO → Domain.</li>
 *   <li>{@code new ContactPersonLastName(value)} — unvalidated, for
 *       Entity → Domain. See ADR-007.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO.</p>
 *
 * @param value the contact-person last name (verbatim)
 */
public record ContactPersonLastName(String value) {

    public ContactPersonLastName {
        // Compact constructor intentionally empty. See ADR-007.
    }

    /**
     * Validated creation from external input (DTO → Domain). Rejects
     * {@code null}; blank is accepted.
     *
     * @param value the last name (verbatim, non-null, blank-allowed)
     * @return a new {@code ContactPersonLastName}
     * @throws InvalidNameException when {@code value} is {@code null}
     */
    public static ContactPersonLastName create(String value) {
        if (value == null) {
            throw new InvalidNameException("contactPersonLastName");
        }
        return new ContactPersonLastName(value);
    }
}
