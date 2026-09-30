package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidPaymentDaysException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Fixed payment days within the month. The validated factory stores the
 * list as supplied and re-orders it <strong>ascending</strong> as a
 * domain invariant — the order the caller passes is irrelevant; the
 * VO guarantees a canonical, sorted view to every consumer.
 * <p>
 * Adapter-specific size caps (e.g. Wingest today rejects more than 2
 * entries) live in the adapter — the domain allows any number of
 * payment days, including zero (most customers pay on a fixed offset
 * from the invoice date and carry an empty list).
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #of(List)} — validated, for DTO → Domain. Accepts
 *       {@code null} (returns {@code null}), empty list, and any
 *       {@code List<Integer>} with each entry in {@code [1, 31]},
 *       no {@code null} entries, and no duplicates. The stored list
 *       is sorted ascending.</li>
 *   <li>{@code new PaymentDays(days)} — unvalidated, for Entity →
 *       Domain. The canonical constructor takes a pre-built
 *       {@code List<PaymentDay>}, makes a defensive copy, and stores
 *       it verbatim — no sorting, no entry validation. The caller is
 *       responsible for the content. See ADR-007.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO.</p>
 *
 * @param days immutable list of payment days (verbatim in bypass)
 */
public record PaymentDays(List<PaymentDay> days) {

    public PaymentDays {
        days = List.copyOf(days);
    }

    /**
     * Validated creation from external input (DTO → Domain). Accepts
     * {@code List<Integer>} (positional order is irrelevant — the VO
     * sorts ascending as an invariant) so DTOs can pass the raw JSON
     * list straight through without sorting upstream.
     *
     * @param raw candidate payment days (nullable; empty is valid;
     *            entries in {@code [1, 31]}, no duplicates, no nulls)
     * @return a new {@code PaymentDays} sorted ascending, or
     *         {@code null} when {@code raw} is {@code null}
     * @throws InvalidPaymentDaysException when any invariant is violated
     */
    public static PaymentDays of(List<Integer> raw) {
        if (raw == null) {
            return null;
        }
        if (raw.isEmpty()) {
            return new PaymentDays(List.of());
        }
        Set<Integer> seen = new LinkedHashSet<>();
        for (Integer d : raw) {
            if (d == null) {
                throw new InvalidPaymentDaysException("null entry");
            }
            if (d < 1 || d > 31) {
                throw new InvalidPaymentDaysException("outOfRange:" + d);
            }
            if (!seen.add(d)) {
                throw new InvalidPaymentDaysException("duplicate:" + d);
            }
        }
        List<Integer> sorted = new ArrayList<>(seen);
        Collections.sort(sorted);
        List<PaymentDay> wrapped = new ArrayList<>(sorted.size());
        for (Integer d : sorted) {
            wrapped.add(new PaymentDay(d));
        }
        return new PaymentDays(List.copyOf(wrapped));
    }

    /**
     * Returns the immutable list of payment days.
     *
     * @return unmodifiable list of {@link PaymentDay} in canonical order
     */
    public List<PaymentDay> values() {
        return days;
    }
}