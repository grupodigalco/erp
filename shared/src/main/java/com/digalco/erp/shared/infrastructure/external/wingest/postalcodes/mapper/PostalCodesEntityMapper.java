package com.digalco.erp.shared.infrastructure.external.wingest.postalcodes.mapper;

import com.digalco.erp.shared.infrastructure.external.wingest.postalcodes.entity.PostalCodesEntity;
import com.digalco.erp.shared.infrastructure.external.projection.PostalCodeProjection;

/**
 * Pure static mapper between {@link PostalCodesEntity} (JPA mirror) and
 * {@link PostalCodeProjection} (reference-data projection).
 * <p>
 * Spring-free, no Lombok, no annotations. One static method:
 * {@link #toProjection} (entity &rarr; projection).
 *
 * <h2>Why no {@code toJpa}?</h2>
 *
 * The postal-code table is reference data &mdash; the bridge never writes
 * to it. The mapper therefore projects entity &rarr; domain only; the JPA
 * entity is created and persisted by Wingest's own upstream processes.
 *
 * <h2>Trim happens at TWO layers (per design &sect;6.4)</h2>
 * <ol>
 *   <li>The JPA {@code TrimmedStringConverter} trims {@code char(N)} columns
 *       on read and write &mdash; but it CANNOT be applied to
 *       {@code @Id}-annotated fields (JPA constraint).</li>
 *   <li>This mapper trims defensively as the last step on
 *       {@link #toProjection} &mdash; protecting both the direct
 *       unit-test instantiation path (no JPA in play) and the {@code codpos}
 *       {@code @Id} field that bypasses the converter.</li>
 * </ol>
 */
public final class PostalCodesEntityMapper {

    private PostalCodesEntityMapper() {
        // Utility class &mdash; no instances.
    }

    /**
     * Convert a JPA entity into a reference-data {@link PostalCodeProjection}.
     * <p>
     * Defensive trim on {@code codpos} (the {@code @Id} field that bypasses
     * the JPA converter) and on {@code codpais} (defence in depth &mdash;
     * the converter already trimmed at the JDBC boundary).
     *
     * @param e the entity (non-null)
     * @return the projection (non-null)
     */
    public static PostalCodeProjection toProjection(PostalCodesEntity e) {
        String codpos = safeTrim(e.getCodpos());
        String codpais = safeTrim(e.getCodpais());
        String pais = safeTrim(e.getCountry());
        return new PostalCodeProjection(
                codpos,
                e.getPob(),
                e.getProv(),
                pais,
                codpais);
    }

    private static String safeTrim(String value) {
        return value == null ? null : value.trim();
    }
}
