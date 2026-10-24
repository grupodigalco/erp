package com.digalco.erp.provider.infrastructure.erp.wingest.gateway;

import com.digalco.erp.provider.application.ports.ErpProviderGateway;
import com.digalco.erp.provider.application.ports.TechnicalError;
import com.digalco.erp.provider.domain.entities.Provider;
import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntity;
import com.digalco.erp.provider.infrastructure.erp.wingest.mapper.ProviderEntityMapper;
import com.digalco.erp.provider.infrastructure.erp.wingest.repository.WingestProviderJpaRepository;
import com.digalco.erp.provider.infrastructure.erp.wingest.testutil.ProviderMother;
import com.digalco.erp.shared.application.usecase.PostalCodeProjectionResolver;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.infrastructure.config.SharedConfiguration;
import com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.config.WingestPostalCodeLookupConfiguration;
import com.digalco.erp.shared.infrastructure.erp.projection.PaymentMethodProjection;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;
import com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.entity.PaymentMethodsEntity;
import com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.repository.WingestPaymentMethodGateway;
import com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.entity.PostalCodesEntity;
import com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.repository.WingestPostalCodeGateway;
import com.digalco.erp.shared.result.Result;
import com.digalco.erp.testsupport.mssql.AbstractMssqlIT;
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
import org.springframework.test.context.ActiveProfiles;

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

    private static final PostalCodeProjection ES_PROJECTION =
            new PostalCodeProjection("15010", "A Coruña", "A Coruña", "España", "ES");
    private static final PaymentMethodProjection PM_PROJECTION =
            new PaymentMethodProjection("00", "Recibo 30 días", false);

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

    @BeforeEach
    void seedLookups() {
        PostalCodesEntity postal = new PostalCodesEntity();
        postal.setCodpos("15010");
        postal.setPob("A Coruña");
        postal.setProv("A Coruña");
        postal.setCountry("España");
        postal.setCodpais("ES");
        em.persistAndFlush(postal);

        PaymentMethodsEntity forpag = new PaymentMethodsEntity();
        forpag.setForpag("00");
        forpag.setDes("Recibo 30 días");
        forpag.setRecimp(true);
        em.persistAndFlush(forpag);

        em.clear();
    }

    @Nested
    @DisplayName("persistence (insert / update / findByCode)")
    class Persistence {

        @Test
        @DisplayName("save inserts a new provider → Ok(provider), exactly 1 row in proveedo")
        void saveInsertsNewProvider() {
            Provider input = ProviderMother.aValidProvider()
                    .withCode(1234567)
                    .withLegalName("ACME PROVEEDOR S.L.")
                    .build();

            Result<Provider, TechnicalError> result = gateway.save(input, PM_PROJECTION, ES_PROJECTION);

            assertThat(result).isInstanceOf(Result.Ok.class);
            assertThat(countProviderRows()).isEqualTo(1L);
            ProviderEntity found = em.find(ProviderEntity.class, 1234567);
            assertThat(found).isNotNull();
            assertThat(found.getIdentification().getNom()).isEqualTo("ACME PROVEEDOR S.L.");
        }

        @Test
        @DisplayName("save updates existing provider (same code) → Ok(provider), still 1 row, content updated")
        void saveUpdatesExistingProvider() {
            Provider seedInput = ProviderMother.aValidProvider()
                    .withCode(1234567)
                    .withLegalName("ORIGINAL NOM")
                    .withVatNumber("B00000000")
                    .build();
            Result<Provider, TechnicalError> seed = gateway.save(seedInput, PM_PROJECTION, ES_PROJECTION);
            assertThat(seed).isInstanceOf(Result.Ok.class);
            assertThat(countProviderRows()).isEqualTo(1L);

            Provider input = ProviderMother.aValidProvider()
                    .withCode(1234567)
                    .withLegalName("UPDATED NOM")
                    .withVatNumber("B00000000")
                    .build();

            Result<Provider, TechnicalError> result = gateway.save(input, PM_PROJECTION, ES_PROJECTION);

            assertThat(result).isInstanceOf(Result.Ok.class);
            assertThat(countProviderRows()).isEqualTo(1L);
            ProviderEntity found = em.find(ProviderEntity.class, 1234567);
            assertThat(found).isNotNull();
            assertThat(found.getIdentification().getNom()).isEqualTo("UPDATED NOM");
        }

        @Test
        @DisplayName("save → the reloaded aggregate carries the ERP payment-method name (des)")
        void saveReturnsProviderCarryingTheErpPaymentMethodName() {
            Provider input = ProviderMother.aValidProvider()
                    .withCode(1234568)
                    .withLegalName("ACME PROVEEDOR S.L.")
                    .build();

            Result<Provider, TechnicalError> result = gateway.save(input, PM_PROJECTION, ES_PROJECTION);

            assertThat(result).isInstanceOf(Result.Ok.class);
            Provider saved = ((Result.Ok<Provider, TechnicalError>) result).value();
            assertThat(saved.paymentMethod().paymentMethod())
                    .as("the aggregate rebuilt after the reload must carry the resolved ERP payment-method name")
                    .isNotNull();
            assertThat(saved.paymentMethod().paymentMethod().value())
                    .isEqualTo(PM_PROJECTION.des());
        }

        @Test
        @DisplayName("findByCode returns Optional.of(Provider) when the row exists")
        void findByCodeReturnsProviderWhenExists() {
            em.persistAndFlush(seedEntity(1234567, "EXISTING NOM", "B12345678"));
            em.clear();

            Optional<Provider> result = gateway.findByCode(Code.create(1234567));

            assertThat(result).isPresent();
            assertThat(result.get().identification().code().value()).isEqualTo(1234567);
            assertThat(result.get().identification().legalName().value()).isEqualTo("EXISTING NOM");
        }

        @Test
        @DisplayName("findByCode → the payment-method name is absent (no ERP reference resolved on the read path)")
        void findByCodeKeepsThePaymentMethodNameAbsent() {
            em.persistAndFlush(seedEntity(1234569, "EXISTING NOM", "B12345678"));
            em.clear();

            Optional<Provider> result = gateway.findByCode(Code.create(1234569));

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

    private long countProviderRows() {
        return em.getEntityManager()
                .createQuery("SELECT COUNT(p) FROM ProviderEntity p", Long.class)
                .getSingleResult();
    }

    private ProviderEntity seedEntity(int code, String nom, String cif) {
        Provider seed = ProviderMother.aValidProvider()
                .withCode(code)
                .withLegalName(nom)
                .withVatNumber(cif)
                .build();
        PostalCodeProjection postal = new PostalCodeProjection("15010", "A Coruña",
                "A Coruña", "España", "ES");
        return ProviderEntityMapper.toEntity(seed, "00", postal);
    }
}
