package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidGroupCodeException;

/**
 * Customer-group membership code. In Datom, a cliente may belong to a group:
 * <ul>
 *   <li>the group's <em>parent</em> is itself a cliente whose
 *       {@link com.digalco.erp.shared.domain.valueobjects.Code} matches
 *       the group's {@code groupCode};</li>
 *   <li>the group's <em>children</em> are clientes whose {@code groupCode}
 *       equals the parent's customer code.</li>
 * </ul>
 * Datom enforces the self-referential rule (a child's {@code groupCode} must
 * resolve to an existing cliente that is the group's parent). The bridge
 * does not re-validate that rule — it just persists the value Datom supplies.
 *
 * <p>The validated invariant is {@code value > 0}. The VO is
 * <strong>nullable</strong> at the aggregate level: a standalone cliente
 * (no group) maps to {@code null}, and the mapper writes the DDL default
 * ({@code ""}) to the {@code codter} column.
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #of(Integer)} — nullable factory, for DTO → Domain.
 *       {@code null} passes through; any positive {@code int} wraps;
 *       {@code 0} and negative values throw.</li>
 *   <li>{@code new GroupCode(value)} — unvalidated, for Entity → Domain.
 *       The canonical constructor accepts any {@code int} including
 *       {@code 0} and negatives. See ADR-007.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO.</p>
 *
 * @param value the group's customer code (verbatim in bypass)
 */
public record GroupCode(int value) {

    public GroupCode {
        // Compact constructor intentionally empty. See ADR-007.
    }

    /**
     * Nullable factory for external input (DTO → Domain).
     *
     * @param code candidate group code, or {@code null} for a standalone cliente
     * @return {@code null} when {@code code} is null; otherwise a new
     * {@code GroupCode} wrapping the value
     * @throws InvalidGroupCodeException if {@code code} is non-null and
     * not strictly positive
     */
    public static GroupCode of(Integer code) {
        if (code == null) {
            return null;
        }
        if (code <= 0) {
            throw new InvalidGroupCodeException(code);
        }
        return new GroupCode(code);
    }
}