package com.digalco.erp.shared.infrastructure.external.wingest.mapper;

import com.digalco.erp.shared.domain.valueobjects.Pais;
import com.digalco.erp.shared.domain.valueobjects.Poblacion;
import com.digalco.erp.shared.domain.valueobjects.PostalCode;
import com.digalco.erp.shared.infrastructure.external.wingest.entity.PoblacionEntity;

/**
 * Pure static mapper between {@link PoblacionEntity} (JPA mirror) and
 * {@link Poblacion} (domain value object).
 * <p>
 * Spring-free, no Lombok, no annotations. Two static methods: {@link #toDomain}
 * (entity &rarr; domain) and {@link #toJpa} (domain &rarr; entity).
 *
 * <h2>Trim happens at TWO layers (per design §6.4)</h2>
 * <ol>
 *   <li>The JPA {@code TrimmedStringConverter} trims {@code char(N)} columns
 *       on read and write &mdash; but it CANNOT be applied to
 *       {@code @Id}-annotated fields (JPA constraint).</li>
 *   <li>This mapper trims defensively as the last step on
 *       {@link #toDomain} &mdash; protecting both the direct unit-test
 *       instantiation path (no JPA in play) and the {@code codpos}
 *       {@code @Id} field that bypasses the converter.</li>
 * </ol>
 *
 * <p>Domain VOs ({@link PostalCode}, {@link Pais}) provide additional
 * normalisation (trim + upper-case) in their compact constructors.
 */
public final class PoblacionJpaMapper {

    private PoblacionJpaMapper() {
        // Utility class — no instances.
    }

    /**
     * Convert a JPA entity into a domain {@link Poblacion}.
     * <p>
     * Defensive trim on {@code codpos} (the {@code @Id} field that bypasses
     * the JPA converter) and on {@code codpais} (defence in depth &mdash;
     * the converter already trimmed at the JDBC boundary).
     *
     * @param e the entity (non-null)
     * @return the domain projection (non-null)
     */
    public static Poblacion toDomain(PoblacionEntity e) {
        String codpos = safeTrim(e.getCodpos());
        String codpais = safeTrim(e.getCodpais());
        return new Poblacion(
                new PostalCode(codpos),
                e.getPob(),
                e.getProv(),
                new Pais(codpais));
    }

    /**
     * Convert a domain {@link Poblacion} into a JPA entity.
     * <p>
     * The domain {@link Poblacion} does not carry the country-name column
     * ({@code PAIS varchar(N)} — only the ISO alpha-3 {@link Pais} VO which
     * maps to the {@code CODPAIS char(3)} column). {@code toJpa} therefore
     * populates the 4 columns it can derive from the domain; the country-name
     * {@code PAIS} field is left at the safe-default empty string set by
     * {@link PoblacionEntity}'s constructor.
     *
     * @param p the domain projection (non-null)
     * @return a new JPA entity with {@code codpos}, {@code pob}, {@code prov},
     *         {@code codpais} populated; {@code pais} empty (set explicitly if needed)
     */
    public static PoblacionEntity toJpa(Poblacion p) {
        PoblacionEntity e = new PoblacionEntity();
        e.setCodpos(p.codpos().value());
        e.setPob(p.poblacion());
        e.setProv(p.provincia());
        e.setCodpais(p.pais().value());
        // e.getPais() left at the empty default — the domain doesn't carry the country name.
        return e;
    }

    private static String safeTrim(String value) {
        return value == null ? null : value.trim();
    }
}
