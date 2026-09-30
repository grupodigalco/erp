package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidNameException;

/**
 * First name of the contact person for a customer or supplier.
 * Verbatim from upstream — no {@code trim()}, no normalisation.
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #create(String)} — validated, for DTO → Domain.</li>
 *   <li>{@code new ContactPersonFirstName(value)} — unvalidated, for
 *       Entity → Domain. See ADR-007.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO.</p>
 *
 * @param value the contact-person first name (verbatim)
 */
public record ContactPersonFirstName(String value) {

    public ContactPersonFirstName {
        // Compact constructor intentionally empty. See ADR-007.
    }

    /**
     * Validated creation from external input (DTO → Domain).
     *
     * @param value the first name (verbatim, non-null, non-blank)
     * @return a new {@code ContactPersonFirstName}
     * @throws InvalidNameException when {@code value} is {@code null} or blank
     */
    public static ContactPersonFirstName create(String value) {
        if (value == null || value.isBlank()) {
            throw new InvalidNameException("contactPersonFirstName");
        }
        return new ContactPersonFirstName(value);
    }
}
