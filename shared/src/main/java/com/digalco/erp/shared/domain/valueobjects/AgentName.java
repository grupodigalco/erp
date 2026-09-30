package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidNameException;

/**
 * Free-form name of a commercial agent ({@code "Zoca"}, {@code "Pérez"},
 * etc.) that the bridge matches verbatim against the external ERP's
 * {@code agentes} table. The bridge performs NO lookup or normalisation
 * here — that responsibility belongs to the adapter — but the field,
 * when supplied, must be non-blank so an accidental empty string
 * cannot reach the ERP Externo as a meaningless lookup.
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #create(String)} — validated, for DTO → Domain. Returns
 *       {@code null} when {@code value} is {@code null}; rejects blank
 *       values.</li>
 *   <li>{@code new AgentName(value)} — unvalidated, for Entity → Domain.
 *       The canonical constructor accepts any value including {@code null}
 *       and blank. See ADR-007.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO.</p>
 *
 * @param value the agent name (verbatim)
 */
public record AgentName(String value) {

    /**
     * Validated creation from external input (DTO → Domain). Returns
     * {@code null} when {@code value} is {@code null}; rejects blank
     * values with {@link InvalidNameException}.
     *
     * @param value candidate agent name (verbatim)
     * @return a new {@code AgentName}, or {@code null} when {@code value}
     *         is {@code null}
     * @throws InvalidNameException when {@code value} is non-null and blank
     */
    public static AgentName create(String value) {
        if (value == null) {
            return null;
        }
        if (value.isBlank()) {
            throw new InvalidNameException("agent");
        }
        return new AgentName(value);
    }
}
