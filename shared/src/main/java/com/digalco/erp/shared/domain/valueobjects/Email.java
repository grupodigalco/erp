package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidEmailException;

import java.util.regex.Pattern;

/**
 * Email address with a structural format check. The VO enforces
 * the structural shape {@code local@domain.tld} via a lightweight
 * regular expression; comprehensive RFC 5322 validation lives in the
 * adapter that talks to the external ERP (or in the {@code @Email}
 * constraint at the HTTP boundary), not in this domain layer.
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #create(String)} — validated, for DTO → Domain. Rejects
 *       {@code null}, blank, and any value that does not match the
 *       structural regex.</li>
 *   <li>{@code new Email(value)} — unvalidated, for Entity → Domain.
 *       The canonical constructor accepts any value including
 *       {@code null} and any malformed string. See ADR-007.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO.</p>
 *
 * @param value the email address (verbatim)
 */
public record Email(String value) {

    private static final Pattern PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    public Email {
        // Compact constructor intentionally empty. See ADR-007.
    }

    /**
     * Validated creation from external input (DTO → Domain). Rejects
     * {@code null} ({@code "null"}), blank ({@code "blank"}) and any
     * value that does not match the structural regex
     * ({@code "format"}).
     *
     * @param value the email address (verbatim)
     * @return a new {@code Email}
     * @throws InvalidEmailException when {@code value} is {@code null},
     *         blank or does not match the structural regex
     */
    public static Email create(String value) {
        if (value == null) {
            throw new InvalidEmailException(null, "null");
        }
        if (value.isBlank()) {
            throw new InvalidEmailException(value, "blank");
        }
        if (!PATTERN.matcher(value).matches()) {
            throw new InvalidEmailException(value, "format");
        }
        return new Email(value);
    }
}