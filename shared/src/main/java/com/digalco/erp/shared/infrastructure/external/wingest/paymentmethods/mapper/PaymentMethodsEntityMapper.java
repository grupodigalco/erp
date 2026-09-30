package com.digalco.erp.shared.infrastructure.external.wingest.paymentmethods.mapper;

import com.digalco.erp.shared.infrastructure.external.wingest.paymentmethods.entity.PaymentMethodsEntity;
import com.digalco.erp.shared.infrastructure.external.projection.PaymentMethodProjection;
import java.util.Objects;

/**
 * Pure static mapper between {@link PaymentMethodsEntity} (JPA mirror) and
 * {@link PaymentMethodProjection} (reference-data projection).
 * <p>
 * Spring-free, no Lombok, no annotations. One static method:
 * {@link #toProjection}.
 *
 * <h2>Why no {@code toJpa}?</h2>
 *
 * The {@code forpag} table is reference data &mdash; the bridge never writes
 * to it. The mapper therefore projects entity &rarr; projection only; the
 * JPA entity is created and persisted by Wingest's own upstream processes.
 * (REQ-PML-6 read-only invariant + ADR-005 &sect;"Reference-data
 * projections" + design &sect;8.2.) The reference-data projection pattern
 * precedent is {@link com.digalco.erp.shared.infrastructure.external.wingest.postalcodes.mapper.PostalCodesEntityMapper}.
 *
 * <h2>Trim happens at TWO layers (per design &sect;8.2)</h2>
 * <ol>
 *   <li>The JPA {@code TrimmedStringConverter} would trim {@code FORPAG char(2)}
 *       on read and write &mdash; but it CANNOT be applied to
 *       {@code @Id}-annotated fields (JPA restriction enforced by Hibernate
 *       7.4). Hibernate's default {@code StringType} therefore trims the
 *       {@code char(N)} value on read at the JDBC boundary.</li>
 *   <li>This mapper trims defensively as the last step on
 *       {@link #toProjection} &mdash; protecting both the direct
 *       unit-test instantiation path (no JPA in play) and any future
 *       {@code forpag} read that bypasses Hibernate's default trim.</li>
 * </ol>
 */
public final class PaymentMethodsEntityMapper {

    private PaymentMethodsEntityMapper() {
        // Utility class &mdash; no instances.
    }

    /**
     * Convert a JPA entity into a reference-data {@link PaymentMethodProjection}.
     * <p>
     * Defensive trim on {@code forpag} (the {@code @Id} field that bypasses
     * the JPA converter). {@code des} (varchar) and {@code recimp} (boolean)
     * are passed through verbatim.
     *
     * @param e the entity (non-null)
     * @return the projection (non-null)
     */
    public static PaymentMethodProjection toProjection(PaymentMethodsEntity e) {
        Objects.requireNonNull(e, "PaymentMethodsEntity must not be null");

        String forpag = safeTrim(e.getForpag());
        return new PaymentMethodProjection(
                forpag,
                e.getDes(),
                e.isRecimp());
    }

    private static String safeTrim(String value) {
        return value == null ? null : value.trim();
    }
}