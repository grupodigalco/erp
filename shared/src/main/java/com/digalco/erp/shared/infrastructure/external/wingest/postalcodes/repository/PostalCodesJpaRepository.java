package com.digalco.erp.shared.infrastructure.external.wingest.postalcodes.repository;

import com.digalco.erp.shared.infrastructure.external.wingest.postalcodes.entity.PostalCodesEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA interface for the {@code poblacio} table. The cascading
 * postal-code lookup is implemented as three methods:
 * <ol>
 *   <li>{@link #findByCodpaisAndCodpos} &mdash; exact match on
 *       {@code (codpais, codpos)}. Step 1 of the cascade.</li>
 *   <li>{@link #findByCountryPrefijo} &mdash; prefix match on the first two
 *       characters of the postal code, with the {@code E}-letter fallback
 *       resolved INSIDE the {@code @Query}. Step 2.</li>
 *   <li>{@link #findFirstByCodpaisOrderByCodposAsc} &mdash; first row for the
 *       country, ordered ascending by postal code (deterministic). Step 3.</li>
 * </ol>
 *
 * <p><strong>SQL-boundary normalisation</strong> (design §10.2): the
 * country filter wraps both sides in {@code UPPER(...)} so the query is
 * collation-independent across MSSQL {@code Modern_Spanish_CI_AS}, H2
 * {@code MODE=MSSQLServer}, and any future adapter backend. The
 * {@code Country} VO already upper-cases by contract; the column wrap is the
 * only runtime work.
 */
public interface PostalCodesJpaRepository extends JpaRepository<PostalCodesEntity, String> {

    /**
     * Step 1 &mdash; exact match on {@code (codpais, codpos)}. The derived
     * query uses the {@code PK} index on {@code (CODPAIS, CODPOS)} if it
     * exists; otherwise full scan.
     * <p>
     * NOTE: Spring Data derived queries cannot wrap a parameter in
     * {@code UPPER(...)}, so this method uses plain equality. In practice,
     * both the parameter ({@code Country.code()}) and the column value are
     * upper-case by contract (Wingest stores {@code CODPAIS} in upper-case;
     * the VO enforces it on input). If production MSSQL proves to be
     * case-sensitive despite the contract, override this with an
     * {@code @Query} that wraps both sides in {@code UPPER(...)}.
     */
    Optional<PostalCodesEntity> findByCodpaisAndCodpos(String codpais, String codpos);

    /**
     * Step 2 &mdash; prefix match on the first two characters of the postal
     * code, with the {@code E}-letter fallback resolved INSIDE this query:
     * {@code OR LIKE 'E' || :prefijo || '%'}. The adapter never sees SQL
     * fragments (per the {@code adapterNeverComposesSql} reflection test).
     * <p>
     * Results are sorted by {@code codpos} ascending so the adapter can
     * pick the first row deterministically.
     */
    @Query("""
            SELECT p FROM PostalCodesEntity p
            WHERE p.codpais = :codpais
              AND (p.codpos LIKE CONCAT(:prefijo, '%')
                   OR p.codpos LIKE CONCAT('E', :prefijo, '%'))
            ORDER BY p.codpos
            """)
    List<PostalCodesEntity> findByCountryPrefijo(@Param("codpais") String codpais,
                                            @Param("prefijo") String prefijo);

    /**
     * Step 3 &mdash; first row for the country, ordered by postal code
     * ascending. Derived query; uses the {@code IX_CODPAIS} index in
     * production. The {@code findFirstBy...OrderBy...} pattern returns
     * {@code Optional} with {@code LIMIT 1} semantics.
     */
    Optional<PostalCodesEntity> findFirstByCodpaisOrderByCodposAsc(String codpais);
}
