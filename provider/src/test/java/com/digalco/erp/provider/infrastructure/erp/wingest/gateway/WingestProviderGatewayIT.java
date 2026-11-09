package com.digalco.erp.provider.infrastructure.erp.wingest.gateway;

import com.digalco.erp.provider.application.ports.ErpProviderGateway;
import com.digalco.erp.provider.application.ports.TechnicalError;
import com.digalco.erp.provider.domain.entities.Provider;
import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntity;
import com.digalco.erp.provider.infrastructure.erp.wingest.mapper.ProviderEntityMapper;
import com.digalco.erp.provider.infrastructure.erp.wingest.repository.WingestProviderJpaRepository;
import com.digalco.erp.provider.infrastructure.erp.wingest.testutil.ProviderMother;
import com.digalco.erp.provider.testutil.Provider3366;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.infrastructure.config.SharedConfiguration;
import com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.repository.WingestPaymentMethodGateway;
import com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.config.WingestPostalCodeLookupConfiguration;
import com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.repository.WingestPostalCodeGateway;
import com.digalco.erp.shared.result.Result;
import com.digalco.erp.testsupport.mssql.AbstractMssqlIT;
import com.digalco.erp.testsupport.mssql.MssqlSeedScripts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@EntityScan(basePackages = {
        "com.digalco.erp.provider.infrastructure.erp.wingest.entity",
        "com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.entity",
        "com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.entity"
})
@Import({
        SharedConfiguration.class,
        WingestPostalCodeLookupConfiguration.class,
        WingestPostalCodeGateway.class,
        WingestPaymentMethodGateway.class
})
@EnableJpaRepositories(basePackages = {
        "com.digalco.erp.provider.infrastructure.erp.wingest.repository",
        "com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.repository",
        "com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.repository"
})
@DisplayName("WingestProviderGateway (port impl — persistence only)")
class WingestProviderGatewayIT extends AbstractMssqlIT {

    @SpringBootConfiguration
    @EnableAutoConfiguration
    static class TestConfig {

        @Bean
        WingestProviderGateway wingestProviderGateway(WingestProviderJpaRepository jpaRepository) {
            return new WingestProviderGateway(jpaRepository);
        }
    }

    @Autowired
    private ErpProviderGateway gateway;

    @Autowired
    private TestEntityManager em;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void seedTheMasterDataTheProviderResolvesAgainst() {
        // The real provider 3366 (CHG-Meridian AG) and its master data — the payment
        // method XI and the population DE-64521 — are written by a script on its own
        // connection, outside the test transaction, so their rows survive every test
        // method. The script runs FIRST, before any JPA write: it reads and rewrites the
        // `forpag` and `poblacio` tables on its own connection, and that read would block
        // while this transaction held an uncommitted write on the same table.
        MssqlSeedScripts.seedWingestProvider();

        em.clear();
    }

    @Nested
    @DisplayName("persistence (insert / update)")
    class Persistence {

        @Test
        @DisplayName("save inserts a new provider → Ok(provider), exactly 1 row in proveedo")
        void saveInsertsNewProvider() {
            Provider input = ProviderMother.aValidProvider()
                    .withCode(3367)
                    .withLegalName("ACME PROVEEDOR S.L.")
                    .build();

            Result<Provider, TechnicalError> result =
                    gateway.save(input, Provider3366.PAYMENT_METHOD, Provider3366.POPULATION);

            assertThat(result).isInstanceOf(Result.Ok.class);
            assertThat(countProviderRows(3367)).isEqualTo(1L);
            ProviderEntity found = em.find(ProviderEntity.class, 3367);
            assertThat(found).isNotNull();
            assertThat(found.getIdentification().getNom()).isEqualTo("ACME PROVEEDOR S.L.");
        }

        @Test
        @DisplayName("save updates existing provider (same code) → Ok(provider), still 1 row, content updated")
        void saveUpdatesExistingProvider() {
            Provider seedInput = ProviderMother.aValidProvider()
                    .withCode(3368)
                    .withLegalName("ORIGINAL NOM")
                    .build();
            Result<Provider, TechnicalError> seed =
                    gateway.save(seedInput, Provider3366.PAYMENT_METHOD, Provider3366.POPULATION);
            assertThat(seed).isInstanceOf(Result.Ok.class);
            assertThat(countProviderRows(3368)).isEqualTo(1L);

            Provider input = ProviderMother.aValidProvider()
                    .withCode(3368)
                    .withLegalName("UPDATED NOM")
                    .build();

            Result<Provider, TechnicalError> result =
                    gateway.save(input, Provider3366.PAYMENT_METHOD, Provider3366.POPULATION);

            assertThat(result).isInstanceOf(Result.Ok.class);
            assertThat(countProviderRows(3368)).isEqualTo(1L);
            ProviderEntity found = em.find(ProviderEntity.class, 3368);
            assertThat(found).isNotNull();
            assertThat(found.getIdentification().getNom()).isEqualTo("UPDATED NOM");
        }

        @Test
        @DisplayName("save → the reloaded aggregate carries the ERP payment-method name (des)")
        void saveReturnsProviderCarryingTheErpPaymentMethodName() {
            Provider input = ProviderMother.aValidProvider()
                    .withCode(3369)
                    .build();

            Result<Provider, TechnicalError> result =
                    gateway.save(input, Provider3366.PAYMENT_METHOD, Provider3366.POPULATION);

            assertThat(result).isInstanceOf(Result.Ok.class);
            Provider saved = ((Result.Ok<Provider, TechnicalError>) result).value();
            assertThat(saved.paymentMethod().paymentMethod())
                    .as("the aggregate rebuilt after the reload must carry the resolved ERP payment-method name")
                    .isNotNull();
            assertThat(saved.paymentMethod().paymentMethod().value())
                    .isEqualTo(Provider3366.PAYMENT_METHOD.description());
        }

    }

    @Nested
    @DisplayName("the real provider 3366 (CHG-Meridian AG) seeded by the script")
    class TheSeededRealProvider {

        @Test
        @DisplayName("the seeded provider is present exactly once in proveedo")
        void theSeededProviderIsPresentExactlyOnce() {
            assertThat(countProviderRows(Provider3366.CODE))
                    .as("the seeded provider 3366 is committed outside the test transaction")
                    .isEqualTo(1L);
        }

        @Test
        @DisplayName("the physical columns of the seeded row match the seed script")
        void thePhysicalColumnsOfTheSeededRowMatchTheSeedScript() {
            Map<String, Object> row = jdbcTemplate.queryForMap(
                    "SELECT CODPRO AS CODPRO, NOM AS NOM, CIF AS CIF, TIPODNI AS TIPODNI, "
                            + "TIPIVACL2 AS TIPIVACL2, TIPIVA AS TIPIVA, REGIVA AS REGIVA, "
                            + "TIPPOR AS TIPPOR, "
                            + "FORPAG AS FORPAG, TEL1 AS TEL1, TEL2 AS TEL2, EMAIL AS EMAIL, "
                            + "PERCON AS PERCON, CALL1 AS CALL1, CALL2 AS CALL2, CODPOS AS CODPOS, "
                            + "USUPROP AS USUPROP FROM proveedo WHERE CODPRO = ?",
                    Provider3366.CODE);

            assertThat(intOf(row, "CODPRO")).isEqualTo(Provider3366.CODE);
            assertThat(row.get("NOM")).isEqualTo(Provider3366.LEGAL_NAME);
            assertThat(row.get("CIF")).isEqualTo(Provider3366.CIF_COLUMN);
            assertThat(intOf(row, "TIPODNI")).isEqualTo(1);
            assertThat(intOf(row, "TIPIVACL2")).isEqualTo(2);
            assertThat(row.get("TIPIVA")).isEqualTo("M");
            assertThat(row.get("REGIVA")).isEqualTo("");
            assertThat(row.get("TIPPOR")).isEqualTo(Provider3366.SHIPPING_SERVICE);
            assertThat(row.get("FORPAG")).isEqualTo(Provider3366.PAYMENT_METHOD_CODE);
            assertThat(row.get("TEL1")).isEqualTo(Provider3366.PHONE);
            assertThat(row.get("TEL2")).isEqualTo("");
            assertThat(row.get("EMAIL")).isEqualTo(Provider3366.EMAIL);
            assertThat(row.get("PERCON")).isEqualTo(Provider3366.CONTACT_PERSON);
            assertThat(row.get("CALL1")).isEqualTo(Provider3366.STREET);
            assertThat(row.get("CALL2")).isEqualTo(Provider3366.CITY);
            assertThat(row.get("CODPOS")).isEqualTo(Provider3366.POSTAL_CODE);
            assertThat(row.get("USUPROP")).isEqualTo(Provider3366.USUPROP);
        }
    }

    // The row count is scoped to the code under test: the seeded provider 3366 is
    // committed outside the test transaction, so a global count would mix the seeded
    // row with the rows the test rolls back.
    private long countProviderRows(int code) {
        return em.getEntityManager()
                .createQuery("SELECT COUNT(p) FROM ProviderEntity p WHERE p.codpro = :code", Long.class)
                .setParameter("code", code)
                .getSingleResult();
    }

    private ProviderEntity seedEntity(int code, String nom) {
        Provider seed = ProviderMother.aValidProvider()
                .withCode(code)
                .withLegalName(nom)
                .build();
        return ProviderEntityMapper.toEntity(seed,
                Provider3366.PAYMENT_METHOD.paymentMethodCode(),
                Provider3366.POPULATION);
    }

    private static int intOf(Map<String, Object> row, String column) {
        return ((Number) row.get(column)).intValue();
    }
}
