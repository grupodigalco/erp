package com.digalco.erp.customer.infrastructure.erp.wingest.adapter;

import com.digalco.erp.customer.application.ports.ErpCustomerGateway;
import com.digalco.erp.customer.application.ports.TechnicalError;
import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntityMother;
import com.digalco.erp.customer.infrastructure.erp.wingest.testutil.CustomerMother;
import com.digalco.erp.shared.application.usecase.PostalCodeProjectionResolver;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.infrastructure.config.SharedConfiguration;
import com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.config.WingestPostalCodeLookupConfiguration;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;
import com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.repository.WingestPaymentMethodGateway;
import com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.repository.WingestPostalCodeGateway;
import com.digalco.erp.shared.result.Result;
import com.digalco.erp.customer.infrastructure.erp.wingest.repository.WingestCustomerJpaRepository;
import com.digalco.erp.testsupport.mssql.AbstractMssqlIT;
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
        "com.digalco.erp.customer.infrastructure.erp.wingest.entity",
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
        "com.digalco.erp.customer.infrastructure.erp.wingest.repository",
        "com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.repository",
        "com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.repository"
})
@DisplayName("WingestCustomerGateway (port impl — persistence only)")
class WingestCustomerGatewayIT extends AbstractMssqlIT {

    private static final PostalCodeProjection ES_PROJECTION =
            new PostalCodeProjection("15010", "A Coruña", "A Coruña", "España", "ES");

    @SpringBootConfiguration
    @EnableAutoConfiguration
    static class TestConfig {

        @Bean
        WingestCustomerGateway wingestCustomerGateway(
                PostalCodeProjectionResolver postalCodeProjectionResolver,
                WingestCustomerJpaRepository jpaRepository) {
            return new WingestCustomerGateway(postalCodeProjectionResolver, jpaRepository);
        }
    }

    @Autowired
    private ErpCustomerGateway gateway;

    @Autowired
    private TestEntityManager em;

    @Nested
    @DisplayName("persistence (insert / update / findByCode)")
    class Persistence {

        @Test
        @DisplayName("save inserts a new customer → Ok(customer) and exactly 1 row in DB")
        void saveInsertsNewCustomer() {
            Customer input = CustomerMother.aValidCustomer()
                    .withCode(1234567)
                    .withLegalName("ACME S.L.")
                    .build();

            Result<Customer, TechnicalError> result = gateway.save(input, "00", ES_PROJECTION);

            assertThat(result).isInstanceOf(Result.Ok.class);
            assertThat(countCustomerRows()).isEqualTo(1L);
            CustomerEntity found = em.find(CustomerEntity.class, 1234567);
            assertThat(found).isNotNull();
            assertThat(found.getIdentification().getNom()).isEqualTo("ACME S.L.");
        }

        @Test
        @DisplayName("save updates an existing customer (same code) → Ok(customer), still exactly 1 row, content updated")
        void saveUpdatesExistingCustomer() {
            em.persistAndFlush(CustomerEntityMother.aValidCustomer()
                    .withCodcli(1234567)
                    .withNom("ORIGINAL NOM")
                    .withCif("B00000000")
                    .build());
            em.clear();

            Customer input = CustomerMother.aValidCustomer()
                    .withCode(1234567)
                    .withLegalName("UPDATED NOM")
                    .build();

            Result<Customer, TechnicalError> result = gateway.save(input, "00", ES_PROJECTION);

            assertThat(result).isInstanceOf(Result.Ok.class);
            assertThat(countCustomerRows()).isEqualTo(1L);
            CustomerEntity found = em.find(CustomerEntity.class, 1234567);
            assertThat(found).isNotNull();
            assertThat(found.getIdentification().getNom()).isEqualTo("UPDATED NOM");
        }

        @Test
        @DisplayName("findByCode returns Optional.of(Customer) when the row exists")
        void findByCodeReturnsCustomerWhenExists() {
            em.persistAndFlush(CustomerEntityMother.aValidCustomer()
                    .withCodcli(1234567)
                    .withNom("EXISTING NOM")
                    .withCif("B12345678")
                    .build());
            em.clear();

            Optional<Customer> result = gateway.findByCode(Code.create(1234567));

            assertThat(result).isPresent();
            assertThat(result.get().identification().code().value()).isEqualTo(1234567);
            assertThat(result.get().identification().legalName().value()).isEqualTo("EXISTING NOM");
        }

        @Test
        @DisplayName("findByCode returns Optional.empty() when the row does not exist")
        void findByCodeReturnsEmptyWhenNotExists() {
            Optional<Customer> result = gateway.findByCode(Code.create(9999999));

            assertThat(result).isEmpty();
        }
    }

    private long countCustomerRows() {
        return em.getEntityManager()
                .createQuery("SELECT COUNT(c) FROM CustomerEntity c", Long.class)
                .getSingleResult();
    }
}