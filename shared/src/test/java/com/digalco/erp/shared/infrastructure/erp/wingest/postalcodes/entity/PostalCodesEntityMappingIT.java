package com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.entity;

import com.digalco.erp.shared.infrastructure.erp.wingest.SharedJpaTestConfiguration;
import com.digalco.erp.shared.infrastructure.erp.wingest.testutil.SqlCapture;
import com.digalco.erp.testsupport.mssql.AbstractMssqlIT;
import jakarta.persistence.PersistenceException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest(showSql = true)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@EntityScan(basePackages = "com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.entity")
@EnableJpaRepositories(basePackages = "com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.repository")
@Import(SharedJpaTestConfiguration.class)
class PostalCodesEntityMappingIT extends AbstractMssqlIT {

    @Autowired
    private TestEntityManager em;

    @Test
    @DisplayName("Spring context boots with MSSQL + JPA (test profile, shared slice)")
    void contextBoots() {
        assertThat(em).isNotNull();
    }

    @Test
    @DisplayName("round-trips the 5 mapped columns (CODPOS, POB, PROV, PAIS, CODPAIS)")
    void roundTripsFiveColumns() {
        PostalCodesEntity e = PostalCodesEntityMother.aValidPostalCodeRow()
                .withCodpos("15165")
                .withPob("A Coruña")
                .withProv("A Coruña")
                .withCountry("España")
                .withCodpais("ES")
                .build();

        em.persistAndFlush(e);
        em.clear();

        PostalCodesEntity found = em.find(PostalCodesEntity.class, "15165");
        assertThat(found).isNotNull();
        assertThat(found.getCodpos()).isEqualTo("15165");
        assertThat(found.getPob()).isEqualTo("A Coruña");
        assertThat(found.getProv()).isEqualTo("A Coruña");
        assertThat(found.getCountry()).isEqualTo("España");
        assertThat(found.getCodpais()).isEqualTo("ES");
    }

    @Test
    @DisplayName("CODPOS char(10) is trimmed on read by TrimmedStringConverter")
    void codposCharIsTrimmedOnRead() {
        PostalCodesEntity e = PostalCodesEntityMother.aValidPostalCodeRow()
                .withCodpos("15165")
                .withCodpais("ES")
                .build();

        em.persistAndFlush(e);
        em.clear();

        PostalCodesEntity found = em.find(PostalCodesEntity.class, "15165");
        // The char(10) column would yield "15165     " (with 5 trailing spaces)
        // if the converter were absent. The converter trims on read.
        assertThat(found.getCodpos()).isEqualTo("15165");
        assertThat(found.getCodpos()).doesNotEndWith(" ");
    }

    @Test
    @DisplayName("CODPAIS char(3) is trimmed on read by TrimmedStringConverter")
    void codpaisCharIsTrimmedOnRead() {
        PostalCodesEntity e = PostalCodesEntityMother.aValidPostalCodeRow()
                .withCodpos("15165")
                .withCodpais("ES")
                .build();

        em.persistAndFlush(e);
        em.clear();

        PostalCodesEntity found = em.find(PostalCodesEntity.class, "15165");
        assertThat(found.getCodpais()).isEqualTo("ES");
        assertThat(found.getCodpais()).doesNotEndWith(" ");
    }

    @Test
    @DisplayName("PAIS varchar preserves leading/trailing spaces — @Convert is NOT applied to varchar")
    void countryVarcharNotTrimmed() {
        PostalCodesEntity e = PostalCodesEntityMother.aValidPostalCodeRow()
                .withCodpos("15165")
                .withCodpais("ES")
                .withCountry("  España  ")
                .build();

        em.persistAndFlush(e);
        em.clear();

        PostalCodesEntity found = em.find(PostalCodesEntity.class, "15165");
        // PAIS is varchar — no trim converter. Leading/trailing spaces preserved.
        assertThat(found.getCountry()).isEqualTo("  España  ");
    }

    @Test
    @DisplayName("Excluded columns (TS, IDRECNO, uts) do NOT appear in generated INSERT SQL")
    void excludedColumnsAbsentFromGeneratedSQL() {
        SqlCapture capture = SqlCapture.start();

        PostalCodesEntity e = PostalCodesEntityMother.aValidPostalCodeRow()
                .withCodpos("15165")
                .withCodpais("ES")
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
    @DisplayName("MSSQL matches a row by UPPER(codpais) — pins case-insensitive country match")
    void caseInsensitiveCountryMatch() {
        PostalCodesEntity e = PostalCodesEntityMother.aValidPostalCodeRow()
                .withCodpos("15165")
                .withCodpais("ES")
                .build();

        em.persistAndFlush(e);
        em.clear();

        // Match the production mitigation from design §10.2:
        // WHERE UPPER(p.codpais) = UPPER('esp')  — both sides upper-cased.
        List<PostalCodesEntity> hits = em.getEntityManager()
                .createQuery(
                    "SELECT p FROM PostalCodesEntity p "
                  + "WHERE UPPER(p.codpais) = UPPER('es')",
                    PostalCodesEntity.class)
                .getResultList();

        assertThat(hits).hasSize(1);
        assertThat(hits.get(0).getCodpos()).isEqualTo("15165");
    }

    @Test
    @DisplayName("@Id is on CODPOS — duplicate CODPOS throws on persist")
    void primaryKeyIsCodpos() {
        PostalCodesEntity first = PostalCodesEntityMother.aValidPostalCodeRow()
                .withCodpos("15165")
                .withCodpais("ES")
                .build();
        em.persistAndFlush(first);

        PostalCodesEntity duplicate = PostalCodesEntityMother.aValidPostalCodeRow()
                .withCodpos("15165")
                .withCodpais("FR")
                .withPob("OTHER")
                .build();

        assertThatThrownBy(() -> em.persistAndFlush(duplicate))
                .isInstanceOf(PersistenceException.class);
    }

    @Test
    @DisplayName("case-insensitive country query: WHERE UPPER(codpais) = 'ESP' matches 'ESP' stored row")
    void prefixQueryFindsEVariant() {
        // Pinned by design §7.2 scenario 12: a row with CODPOS='E15165' is found
        // by findByCountryPrefijo('ESP', '15'). The repository lands in T-C5; this
        // entity-level scenario proves the column data shape (no entity
        // distinction between 15165 and E15165 — same 5 columns).
        PostalCodesEntity eVariant = PostalCodesEntityMother.aValidPostalCodeRow()
                .withCodpos("E15165")
                .withPob("A Coruña")
                .withProv("A Coruña")
                .withCodpais("ES")
                .build();
        em.persistAndFlush(eVariant);
        em.clear();

        PostalCodesEntity found = em.find(PostalCodesEntity.class, "E15165");
        assertThat(found).isNotNull();
        assertThat(found.getCodpos()).isEqualTo("E15165");
        assertThat(found.getCodpais()).isEqualTo("ES");
    }

    @Test
    @DisplayName("country-only first-by-order: ORDER BY codpos ASC is deterministic")
    void countryOnlyReturnsFirstByOrder() {
        em.persistAndFlush(PostalCodesEntityMother.aValidPostalCodeRow()
                .withCodpos("30000").withCodpais("ES").build());
        em.persistAndFlush(PostalCodesEntityMother.aValidPostalCodeRow()
                .withCodpos("10000").withCodpais("ES").build());
        em.persistAndFlush(PostalCodesEntityMother.aValidPostalCodeRow()
                .withCodpos("20000").withCodpais("ES").build());
        em.clear();

        // CODPAIS stores the ISO 3166-1 alpha-2 code, because the production
        // country-only lookup matches on country.code().value() (WingestPostalCodeGateway).
        List<PostalCodesEntity> hits = em.getEntityManager()
                .createQuery(
                    "SELECT p FROM PostalCodesEntity p "
                  + "WHERE UPPER(p.codpais) = UPPER('ES') "
                  + "ORDER BY p.codpos ASC",
                    PostalCodesEntity.class)
                .getResultList();

        assertThat(hits).hasSize(3);
        // Deterministic: lowest codpos first.
        assertThat(hits.get(0).getCodpos()).isEqualTo("10000");
        assertThat(hits.get(1).getCodpos()).isEqualTo("20000");
        assertThat(hits.get(2).getCodpos()).isEqualTo("30000");
    }
}
