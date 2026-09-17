package com.digalco.erp.customer.infrastructure.http.controller;

import com.digalco.erp.customer.application.ports.ExternalCustomerRepository;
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
 */
@SpringBootApplication(scanBasePackages = {
        "com.digalco.erp.customer.infrastructure.http.controller",
        "com.digalco.erp.customer.infrastructure.config",
        "com.digalco.erp.shared.infrastructure.security"
})
@EnableConfigurationProperties(ApplicationSecurityProperties.class)
class CustomerTestApplication {

    /**
     * Supplies a Mockito mock for the (still unimplemented)
     * {@link ExternalCustomerRepository} port so the
     * {@code SyncCustomerUseCase} bean can be wired.
     * <p>
     * Individual tests that need behaviour should re-stub this mock with
     * {@code org.mockito.Mockito.when(...)} (the mock is per-test
     * because Spring Boot re-creates the context per test class).
     */
    @TestConfiguration
    static class RepositoryMocks {
        @Bean
        ExternalCustomerRepository externalCustomerRepository() {
            return mock(ExternalCustomerRepository.class);
        }
    }
}
