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
 *   <li>{@link #of(DateTime)} — validated, for DTO → Domain. {@code null}
 *       passes through; rejects any timestamp strictly after
 *       {@link LocalDateTime#now()}.</li>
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
     * Validated creation from external input (DTO → Domain). {@code null}
     * passes through (the field is optional by design). Rejects any
     * timestamp strictly after {@link LocalDateTime#now()}.
     *
     * @param dateTime the wrapped timestamp (nullable)
     * @return a {@code RegistrationDate} wrapping {@code dateTime},
     *         or {@code null} when {@code dateTime} is {@code null}
     * @throws InvalidRegistrationDateException when
     *         {@code dateTime.value()} is non-null and strictly after
     *         {@code LocalDateTime.now()}
     */
    public static RegistrationDate of(DateTime dateTime) {
        if (dateTime == null) {
            return null;
        }
        if (dateTime.value().isAfter(LocalDateTime.now())) {
            throw new InvalidRegistrationDateException(dateTime.value(),
                    "in the future");
        }
        return new RegistrationDate(dateTime);
    }
}