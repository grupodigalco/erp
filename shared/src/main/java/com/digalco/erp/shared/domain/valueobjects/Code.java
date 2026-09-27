package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidCodeException;

/**
 * Natural identifier assigned by an external system (Datom) — <strong>not</strong>
 * an autoincrement local primary key. Used to identify customers, suppliers
 * and any other business entity that originates outside this bridge.
 * <p>
 * The domain invariant is {@code value > 0}. Uniqueness is intentionally
 * <strong>not</strong> enforced here: that responsibility belongs to the
 * repository port (e.g. {@code CustomerRepositoryPort.existsByCode(...)})
 * because it requires querying the database, which is forbidden in this layer.
 * Two {@code Code} values are equal iff their {@code value} fields are equal.
 *
 * @param value positive integer assigned by the external source of truth
 */
public record Code(int value) {

    public Code {
        if (value <= 0) {
            throw new InvalidCodeException(value);
        }
    }

    /**
     * Factory mirroring the canonical record constructor. Reserved as a seam
     * to add normalization or registration logic later without breaking
     * existing call sites.
     *
     * @param value positive integer assigned by the external source of truth
     * @return a new {@code Code}
     * @throws InvalidCodeException if {@code value <= 0}
     */
    public static Code create(int value) {
        return new Code(value);
    }
}
