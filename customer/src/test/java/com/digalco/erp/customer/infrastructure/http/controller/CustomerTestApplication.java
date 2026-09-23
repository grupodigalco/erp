package com.digalco.erp.customer.infrastructure.http.controller;

import com.digalco.erp.customer.application.ports.ExternalCustomerRepository;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import com.digalco.erp.shared.infrastructure.security.ApplicationSecurityProperties;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

import static org.mockito.Mockito.mock;

/**
 * Minimal Spring Boot entry point for customer module tests. Boots the web
 * layer (Jackson converter), security chain, the {@code CustomerConfiguration}
 * bean factory (which exposes {@code SyncCustomerUseCase}) and the
 * controller — nothing else from the {@code app} module.
 * <p>
 * The {@link ExternalCustomerRepository} port has no implementation yet
 * (the JDBC adapter is a follow-up change); tests get a Mockito mock via
 * the nested {@link RepositoryMocks} config so the {@code SyncCustomerUseCase}
 * bean can be wired without a real DB.
 * <p>
 * Post-ADR-006: {@code SyncCustomerUseCase} now also depends on
 * {@link LocatePostalCodeUseCase} (the new mandatory postal-code lookup
 * step). The shared {@code SharedConfiguration} exposes that bean, but
 * it is not in the test scan path; we register a Mockito mock here so
 * the {@code syncCustomerUseCase} factory method can complete. Individual
 * tests that need behaviour should re-stub the mock via
 * {@code org.mockito.Mockito.when(...)} (per-test context recreation).
 */
@SpringBootApplication(scanBasePackages = {
        "com.digalco.erp.customer.infrastructure.http.controller",
        "com.digalco.erp.customer.infrastructure.config",
        "com.digalco.erp.shared.infrastructure.security"
})
@EnableConfigurationProperties(ApplicationSecurityProperties.class)
class CustomerTestApplication {

    /**
     * Supplies Mockito mocks for the ports the {@code SyncCustomerUseCase}
     * bean depends on. Without these mocks the {@code @Bean} factory method
     * would fail at context startup with {@code NoSuchBeanDefinitionException}
     * because the {@code shared/} module's full configuration (with its JPA
     * adapter and DataSource) is intentionally not scanned in this test slice.
     */
    @TestConfiguration
    static class UseCaseDependencies {
        @Bean
        ExternalCustomerRepository externalCustomerRepository() {
            return mock(ExternalCustomerRepository.class);
        }

        @Bean
        LocatePostalCodeUseCase locatePostalCodeUseCase() {
            return mock(LocatePostalCodeUseCase.class);
        }
    }
}
