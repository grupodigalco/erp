package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidRegistrationDateException;
import com.digalco.erp.shared.domain.valueobjects.DateTime;

import java.time.LocalDateTime;

/**
 * Domain-specific VO for a customer's registration timestamp in Datom.
 * Composes a generic {@link DateTime} (which carries the canonical
 * {@code dd-MM-yyyy HH:mm:ss} format) and adds the only domain rule:
 * a registration timestamp cannot be <strong>strictly in the
 * future</strong>.
 * <p>
 * Lives in {@code customer/} (not shared/) because the "not in the
 * future" rule is customer-specific. Other modules that need a future
 * check on their own timestamps will build their own domain VO that
 * composes {@link DateTime} with their own rule.
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #of(DateTime)} — validated, for DTO → Domain. The field
 *       is <strong>required by the domain invariant</strong> ("todo
 *       cliente tiene fecha de alta en Datom"); a {@code null} input
 *       throws {@link InvalidRegistrationDateException} with reason
 *       {@code "required"}. Also rejects any timestamp strictly after
 *       {@link LocalDateTime#now()} (reason {@code "in the future"}).</li>
 *   <li>{@code new RegistrationDate(dateTime)} — unvalidated, for
 *       Entity → Domain. The canonical constructor accepts any
 *       {@link DateTime} including {@code null} and any timestamp —
 *       past, present, or future. See ADR-007.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO.</p>
 *
 * @param dateTime the wrapped timestamp
 */
public record RegistrationDate(DateTime dateTime) {

    /**
     * Validated creation from external input (DTO → Domain). The field
     * is <strong>required</strong> by the domain invariant. Rejects
     * {@code null} (reason {@code "required"}) and any timestamp
     * strictly after {@link LocalDateTime#now()} (reason
     * {@code "in the future"}).
     *
     * @param dateTime the wrapped timestamp (non-null, not in the future)
     * @return a {@code RegistrationDate} wrapping {@code dateTime}
     * @throws InvalidRegistrationDateException when {@code dateTime}
     *         is {@code null} (reason {@code "required"}) or strictly
     *         after {@code LocalDateTime.now()} (reason
     *         {@code "in the future"})
     */
    public static RegistrationDate of(DateTime dateTime) {
        if (dateTime == null) {
            throw new InvalidRegistrationDateException(null, "required");
        }
        if (dateTime.value().isAfter(LocalDateTime.now())) {
            throw new InvalidRegistrationDateException(dateTime.value(),
                    "in the future");
        }
        return new RegistrationDate(dateTime);
    }
}