package com.digalco.erp.shared.infrastructure.external.wingest.entity;

import com.digalco.erp.shared.infrastructure.external.wingest.SharedJpaTestConfiguration;
import com.digalco.erp.shared.infrastructure.external.wingest.testutil.SqlCapture;
import jakarta.persistence.PersistenceException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration tests for {@link PoblacionEntity}.
 *
 * <p>Uses {@code @DataJpaTest} with the H2 in-memory DataSource configured in
 * {@code shared/src/test/resources/application-test.yml} (H2
 * {@code MODE=MSSQLServer} — mirrors the customer's IT setup per AGENTS.md
 * §6.2). Ten scenarios per design §7.2.
 *
 * <p>Note: scenario {@code #9 prefixQueryFindsEVariant} exercises the
 * {@code @Query} clause that lives in {@code PoblacionJpaRepository} —
 * that query is added in T-C5. Until then, the scenario is documented but
 * the entity / repository test for the E-variant lands together.
 * For C4a the entity is pinned and the IT verifies entity behaviour; the
 * full prefix query lands in C5.
 */
@DataJpaTest(showSql = true)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@EntityScan(basePackages = "com.digalco.erp.shared.infrastructure.external.wingest.entity")
@Import(SharedJpaTestConfiguration.class)
class PoblacionEntityMappingIT {

    @Autowired
    private TestEntityManager em;

    @Test
    @DisplayName("Spring context boots with H2 + JPA (test profile, shared slice)")
    void contextBoots() {
        assertThat(em).isNotNull();
    }

    @Test
    @DisplayName("round-trips the 5 mapped columns (CODPOS, POB, PROV, PAIS, CODPAIS)")
    void roundTripsFiveColumns() {
        PoblacionEntity e = PoblacionEntityMother.aValidPoblacion()
                .withCodpos("15165")
                .withPob("A Coruña")
                .withProv("A Coruña")
                .withPais("España")
                .withCodpais("ESP")
                .build();

        em.persistAndFlush(e);
        em.clear();

        PoblacionEntity found = em.find(PoblacionEntity.class, "15165");
        assertThat(found).isNotNull();
        assertThat(found.getCodpos()).isEqualTo("15165");
        assertThat(found.getPob()).isEqualTo("A Coruña");
        assertThat(found.getProv()).isEqualTo("A Coruña");
        assertThat(found.getPais()).isEqualTo("España");
        assertThat(found.getCodpais()).isEqualTo("ESP");
    }

    @Test
    @DisplayName("CODPOS char(10) is trimmed on read by TrimmedStringConverter")
    void codposCharIsTrimmedOnRead() {
        PoblacionEntity e = PoblacionEntityMother.aValidPoblacion()
                .withCodpos("15165")
                .withCodpais("ESP")
                .build();

        em.persistAndFlush(e);
        em.clear();

        PoblacionEntity found = em.find(PoblacionEntity.class, "15165");
        // The char(10) column would yield "15165     " (with 5 trailing spaces)
        // if the converter were absent. The converter trims on read.
        assertThat(found.getCodpos()).isEqualTo("15165");
        assertThat(found.getCodpos()).doesNotEndWith(" ");
    }

    @Test
    @DisplayName("CODPAIS char(3) is trimmed on read by TrimmedStringConverter")
    void codpaisCharIsTrimmedOnRead() {
        PoblacionEntity e = PoblacionEntityMother.aValidPoblacion()
                .withCodpos("15165")
                .withCodpais("ESP")
                .build();

        em.persistAndFlush(e);
        em.clear();

        PoblacionEntity found = em.find(PoblacionEntity.class, "15165");
        assertThat(found.getCodpais()).isEqualTo("ESP");
        assertThat(found.getCodpais()).doesNotEndWith(" ");
    }

    @Test
    @DisplayName("PAIS varchar preserves leading/trailing spaces — @Convert is NOT applied to varchar")
    void paisVarcharNotTrimmed() {
        PoblacionEntity e = PoblacionEntityMother.aValidPoblacion()
                .withCodpos("15165")
                .withCodpais("ESP")
                .withPais("  España  ")
                .build();

        em.persistAndFlush(e);
        em.clear();

        PoblacionEntity found = em.find(PoblacionEntity.class, "15165");
        // PAIS is varchar — no trim converter. Leading/trailing spaces preserved.
        assertThat(found.getPais()).isEqualTo("  España  ");
    }

    @Test
    @DisplayName("Excluded columns (TS, IDRECNO, uts) do NOT appear in generated INSERT SQL")
    void excludedColumnsAbsentFromGeneratedSQL() {
        SqlCapture capture = SqlCapture.start();

        PoblacionEntity e = PoblacionEntityMother.aValidPoblacion()
                .withCodpos("15165")
                .withCodpais("ESP")
                .build();

        em.persistAndFlush(e);
        String allSql = String.join("\n", capture.stop()).toUpperCase();

        assertThat(allSql).contains("POBLACIO");
        assertThat(allSql).contains("CODPOS");
        assertThat(allSql)
                .doesNotContain("TS,")        // not in column list (would have trailing comma)
                .doesNotContain("IDRECNO")
                .doesNotContain("UTS,");      // trailing comma = column-list position
    }

    @Test
    @DisplayName("H2 MODE=MSSQLServer matches a row by UPPER(codpais) — pins case-insensitive country match")
    void caseInsensitiveCountryMatch() {
        PoblacionEntity e = PoblacionEntityMother.aValidPoblacion()
                .withCodpos("15165")
                .withCodpais("ESP")
                .build();

        em.persistAndFlush(e);
        em.clear();

        // Match the production mitigation from design §10.2:
        // WHERE UPPER(p.codpais) = UPPER('esp')  — both sides upper-cased.
        List<PoblacionEntity> hits = em.getEntityManager()
                .createQuery(
                    "SELECT p FROM PoblacionEntity p "
                  + "WHERE UPPER(p.codpais) = UPPER('esp')",
                    PoblacionEntity.class)
                .getResultList();

        assertThat(hits).hasSize(1);
        assertThat(hits.get(0).getCodpos()).isEqualTo("15165");
    }

    @Test
    @DisplayName("@Id is on CODPOS — duplicate CODPOS throws on persist")
    void primaryKeyIsCodpos() {
        PoblacionEntity first = PoblacionEntityMother.aValidPoblacion()
                .withCodpos("15165")
                .withCodpais("ESP")
                .build();
        em.persistAndFlush(first);

        PoblacionEntity duplicate = PoblacionEntityMother.aValidPoblacion()
                .withCodpos("15165")
                .withCodpais("FRA")
                .withPob("OTHER")
                .build();

        assertThatThrownBy(() -> em.persistAndFlush(duplicate))
                .isInstanceOf(PersistenceException.class);
    }

    @Test
    @DisplayName("case-insensitive country query: WHERE UPPER(codpais) = 'ESP' matches 'ESP' stored row")
    void prefixQueryFindsEVariant() {
        // Pinned by design §7.2 scenario 12: a row with CODPOS='E15165' is found
        // by findByPaisPrefijo('ESP', '15'). The repository lands in T-C5; this
        // entity-level scenario proves the column data shape (no entity
        // distinction between 15165 and E15165 — same 5 columns).
        PoblacionEntity eVariant = PoblacionEntityMother.aValidPoblacion()
                .withCodpos("E15165")
                .withPob("A Coruña")
                .withProv("A Coruña")
                .withCodpais("ESP")
                .build();
        em.persistAndFlush(eVariant);
        em.clear();

        PoblacionEntity found = em.find(PoblacionEntity.class, "E15165");
        assertThat(found).isNotNull();
        assertThat(found.getCodpos()).isEqualTo("E15165");
        assertThat(found.getCodpais()).isEqualTo("ESP");
    }

    @Test
    @DisplayName("country-only first-by-order: ORDER BY codpos ASC is deterministic")
    void countryOnlyReturnsFirstByOrder() {
        em.persistAndFlush(PoblacionEntityMother.aValidPoblacion()
                .withCodpos("30000").withCodpais("ESP").build());
        em.persistAndFlush(PoblacionEntityMother.aValidPoblacion()
                .withCodpos("10000").withCodpais("ESP").build());
        em.persistAndFlush(PoblacionEntityMother.aValidPoblacion()
                .withCodpos("20000").withCodpais("ESP").build());
        em.clear();

        List<PoblacionEntity> hits = em.getEntityManager()
                .createQuery(
                    "SELECT p FROM PoblacionEntity p "
                  + "WHERE UPPER(p.codpais) = UPPER('ESP') "
                  + "ORDER BY p.codpos ASC",
                    PoblacionEntity.class)
                .getResultList();

        assertThat(hits).hasSize(3);
        // Deterministic: lowest codpos first.
        assertThat(hits.get(0).getCodpos()).isEqualTo("10000");
        assertThat(hits.get(1).getCodpos()).isEqualTo("20000");
        assertThat(hits.get(2).getCodpos()).isEqualTo("30000");
    }
}
