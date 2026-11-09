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
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.application.usecase.PostalCodeProjectionResolver;
import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;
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
import java.util.Optional;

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
        WingestProviderGateway wingestProviderGateway(
                PostalCodeProjectionResolver postalCodeProjectionResolver,
                WingestProviderJpaRepository jpaRepository) {
            return new WingestProviderGateway(postalCodeProjectionResolver, jpaRepository);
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
    @DisplayName("persistence (insert / update / findByCode)")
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

        @Test
        @DisplayName("findByCode returns Optional.of(Provider) when the row exists")
        void findByCodeReturnsProviderWhenExists() {
            em.persistAndFlush(seedEntity(3370, "EXISTING NOM"));
            em.clear();

            Optional<Provider> result = gateway.findByCode(Code.create(3370));

            assertThat(result).isPresent();
            assertThat(result.get().identification().code().value()).isEqualTo(3370);
            assertThat(result.get().identification().legalName().value()).isEqualTo("EXISTING NOM");
        }

        @Test
        @DisplayName("findByCode → the payment-method name is absent (no ERP reference resolved on the read path)")
        void findByCodeKeepsThePaymentMethodNameAbsent() {
            em.persistAndFlush(seedEntity(3371, "EXISTING NOM"));
            em.clear();

            Optional<Provider> result = gateway.findByCode(Code.create(3371));

            assertThat(result).isPresent();
            assertThat(result.get().paymentMethod().paymentMethod())
                    .as("the read path resolves no ERP reference — the name is absent, not an empty value object")
                    .isNull();
        }

        @Test
        @DisplayName("findByCode returns Optional.empty() when the row does not exist")
        void findByCodeReturnsEmptyWhenNotExists() {
            Optional<Provider> result = gateway.findByCode(Code.create(9999999));

            assertThat(result).isEmpty();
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
        @DisplayName("findByCode on the seeded provider → the aggregate the bridge rehydrates from the real row")
        void findByCodeReturnsTheRehydratedAggregateOfTheSeededProvider() {
            Optional<Provider> result = gateway.findByCode(Code.create(Provider3366.CODE));

            assertThat(result).isPresent();
            Provider provider = result.get();

            assertThat(provider.identification().code().value()).isEqualTo(Provider3366.CODE);
            assertThat(provider.identification().legalName().value()).isEqualTo(Provider3366.LEGAL_NAME);
            assertThat(provider.identification().vatNumber().value())
                    .as("the DE prefix of the physical CIF column is stripped by the read path")
                    .isEqualTo(Provider3366.VAT_NUMBER);
            assertThat(provider.identification().vatNumber().code().value())
                    .isEqualTo(Provider3366.COUNTRY_CODE);
            assertThat(provider.identification().country().code().value()).isEqualTo(Provider3366.COUNTRY_CODE);
            assertThat(provider.identification().country().name()).isEqualTo(Provider3366.COUNTRY_NAME);
            assertThat(provider.identification().residenceType()).isEqualTo(ResidenceType.EU);
            assertThat(provider.identification().identificationType()).isEqualTo(IdentificationType.NIF_IVA);

            assertThat(provider.billingAddress()).isNotNull();
            assertThat(provider.billingAddress().postalCode().value()).isEqualTo(Provider3366.POSTAL_CODE);
            assertThat(provider.billingAddress().province().value()).isEqualTo(Provider3366.PROVINCE);
            assertThat(provider.billingAddress().country().code().value()).isEqualTo(Provider3366.COUNTRY_CODE);
            assertThat(provider.billingAddress().country().name()).isEqualTo(Provider3366.COUNTRY_NAME);

            assertThat(provider.contact()).isNotNull();
            assertThat(provider.contact().phone().subscriberNumber()).isEqualTo(Provider3366.PHONE);
            assertThat(provider.contact().phone().prefix())
                    .as("the real row has no international prefix in TEL1")
                    .isNull();
            assertThat(provider.contact().email().value()).isEqualTo(Provider3366.EMAIL);
        }

        @Test
        @DisplayName("findByCode on the seeded provider → the city and the shipping service rehydrate, the VAT regime stays absent")
        void findByCodeRehydratesTheCityAndTheShippingServiceAndLeavesTheVatRegimeAbsent() {
            Optional<Provider> result = gateway.findByCode(Code.create(Provider3366.CODE));

            assertThat(result).isPresent();
            Provider provider = result.get();

            assertThat(provider.billingAddress().city())
                    .as("the seeded Wingest row stores the city in CALL2 — the write path projects it there")
                    .isNotNull();
            assertThat(provider.billingAddress().city().value())
                    .isEqualTo(Provider3366.CITY);
            assertThat(provider.commercial().shippingService())
                    .as("the seeded Wingest row stores the 'Portes Pagados' label in TIPPOR")
                    .isNotNull();
            assertThat(provider.commercial().shippingService().value())
                    .isEqualTo(Provider3366.SHIPPING_SERVICE);
            assertThat(provider.identification().vatRegime())
                    .as("the real Wingest row stores an empty REGIVA — the VAT regime is absent, not an empty code")
                    .isNull();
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
