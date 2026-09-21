package com.digalco.erp.shared.infrastructure.external.wingest;

import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;

/**
 * Minimal Spring Boot configuration for the Wingest entity-mapping integration
 * tests in the {@code shared} module. Lives in the {@code wingest} package so
 * that the {@code @DataJpaTest} bootstrapper finds a {@code @SpringBootConfiguration}
 * by walking up from the test's package.
 * <p>
 * Kept intentionally empty: the test slice provides the rest (H2 DataSource
 * from {@code application-test.yml}, Hibernate entity scanning via
 * {@code @EntityScan}). No component scanning is configured — anything beyond
 * the test slice would be noise (web, security, etc.).
 */
@SpringBootConfiguration
@EnableAutoConfiguration
public class SharedJpaTestConfiguration {
}
