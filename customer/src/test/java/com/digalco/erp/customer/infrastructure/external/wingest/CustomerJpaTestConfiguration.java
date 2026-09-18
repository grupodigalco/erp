package com.digalco.erp.customer.infrastructure.external.wingest;

import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;

/**
 * Minimal Spring Boot configuration for the Wingest entity-mapping integration
 * tests. Lives in the {@code wingest} package so that the
 * {@link org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest}
 * bootstrapper finds a {@code @SpringBootConfiguration} by walking up from
 * the test's package.
 *
 * <p>Kept intentionally empty: the test slice provides the rest (H2 DataSource
 * from {@code application-test.yml}, Hibernate entity scanning via
 * {@code @EntityScan}, and explicit {@code @Import(CustomerEntity.class)}).
 * No component scanning is configured — anything beyond the test slice would
 * be noise (web, security, etc.).
 */
@SpringBootConfiguration
@EnableAutoConfiguration
public class CustomerJpaTestConfiguration {
}