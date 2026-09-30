package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidCodeException;

/**
 * Natural identifier assigned by an external system (Datom) — <strong>not</strong>
 * an autoincrement local primary key. Used to identify customers, suppliers
 * and any other business entity that originates outside this bridge.
 * <p>
 * The validated domain invariant is {@code value > 0}. Uniqueness is
 * intentionally <strong>not</strong> enforced here: that responsibility
 * belongs to the gateway port (e.g. {@code ErpCustomerGateway.findByCode(...)})
 * because it requires querying the database, which is forbidden in this
 * layer. Two {@code Code} values are equal iff their {@code value} fields
 * are equal.
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #create(int)} — validated, for DTO → Domain. Rejects
 *       {@code value <= 0}.</li>
 *   <li>{@code new Code(value)} — unvalidated, for Entity → Domain. The
 *       canonical constructor accepts any {@code int} including
 *       {@code 0}, negative, and {@link Integer#MIN_VALUE}. See
 *       ADR-007.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO.</p>
 *
 * @param value the natural identifier (verbatim in bypass)
 */
public record Code(int value) {

    public Code {
        // Compact constructor intentionally empty. See ADR-007.
    }

    /**
     * Validated creation from external input (DTO → Domain).
     *
     * @param value positive integer assigned by the external source of truth
     * @return a new {@code Code}
     * @throws InvalidCodeException if {@code value <= 0}
     */
    public static Code create(int value) {
        if (value <= 0) {
            throw new InvalidCodeException(value);
        }
        return new Code(value);
    }
}