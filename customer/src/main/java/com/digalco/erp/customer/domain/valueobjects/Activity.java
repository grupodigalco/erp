package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidNameException;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Collection of activity classifications assigned to a customer in Datom
 * (e.g. {@code "Particular"}, {@code "Empresa"}, {@code "Organismo Público"}).
 * Each entry is verbatim from the upstream source — no {@code trim()}, no
 * normalisation.
 *
 * <h2>Shape</h2>
 *
 * A customer may carry <strong>one or more</strong> activity codes. The VO
 * holds them as an immutable {@link Set} so {@link #hasActivity(String)}
 * answers the membership question in O(1) and the VO itself can be safely
 * shared across threads / passed by reference.
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #of(Collection)} — validated, for DTO → Domain. Accepts
 *       a {@code Collection<String>} (typically {@code List<String>});
 *       rejects {@code null} collection, empty collection, and any
 *       {@code null} or blank entry. The stored set is built via
 *       {@link LinkedHashSet} (insertion order preserved) and made
 *       immutable via {@link Set#copyOf}.</li>
 *   <li>{@code new Activity(values)} — unvalidated, for Entity → Domain.
 *       The canonical constructor accepts any {@code Set<String>} as-is
 *       and stores an immutable copy. The caller is responsible for the
 *       content (null, blanks, duplicates, etc.). See ADR-007.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO.</p>
 *
 * <h2>Wire format</h2>
 *
 * Datom sends a {@code List<String>}; the {@code CustomerIdentificationDto}
 * mirrors that and the {@code CustomerMapper} does the
 * {@code List → Set} conversion at the boundary.
 *
 * @param values the immutable activity set (verbatim in bypass)
 */
public record Activity(Set<String> values) {

    public Activity {
        // Compact constructor intentionally empty. See ADR-007.
    }

    /**
     * Validated creation from external input (DTO → Domain). Accepts
     * any {@link Collection} (typically the {@code List<String>} the
     * DTO carries) and produces an immutable {@link Activity}.
     * Duplicates in the input are collapsed by the set semantics;
     * insertion order is preserved via {@link LinkedHashSet}.
     *
     * @param activities the activity codes from the wire (non-null,
     *                   non-empty, no blanks)
     * @return a new {@code Activity}
     * @throws InvalidNameException when any invariant is violated
     */
    public static Activity of(Collection<String> activities) {
        if (activities == null) {
            throw new InvalidNameException("activity");
        }
        Set<String> checked = new LinkedHashSet<>(activities.size());
        for (String v : activities) {
            if (v == null || v.isBlank()) {
                throw new InvalidNameException("activity");
            }
            checked.add(v);
        }
        if (checked.isEmpty()) {
            throw new InvalidNameException("activity");
        }
        return new Activity(Set.copyOf(checked));
    }

    /**
     * Membership query used by the customer sync flow (e.g. deciding whether
     * a particular Datom-side activity has a Wingest counterpart that
     * triggers a different downstream action).
     *
     * @param activity the activity code to look up (verbatim)
     * @return {@code true} if {@code activity} is one of the VO's entries
     */
    public boolean hasActivity(String activity) {
        return activity != null && values != null && values.contains(activity);
    }
}