package com.digalco.erp.app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * Spring Boot entry point. The single {@code @SpringBootApplication} of the
 * bridge; lives in the {@code app} module to avoid auto-configuration conflicts
 * (see ADR-002 §4.1).
 * <p>
 * {@code scanBasePackages} widens component discovery to every business module
 * under {@code com.digalco.erp}, so any {@code @Component} / {@code @Service} /
 * {@code @RestController} declared in a sibling module is picked up here.
 *
 * <h2>Why {@code @EnableJpaRepositories} + {@code @EntityScan} live here</h2>
 *
 * {@code scanBasePackages} only widens {@code @ComponentScan}. Spring Data JPA
 * repository scanning and Hibernate entity scanning are independent
 * mechanisms. Without these annotations the runtime application context fails
 * to materialise {@code PostalCodesJpaRepository} (used by the cross-module
 * {@code WingestPostalCodeGateway}). The annotations live here, not in
 * {@code shared/.../SharedConfiguration}, because placing them on the
 * shared config breaks test slices that already pin narrower
 * {@code @EnableJpaRepositories} / {@code @EntityScan} base packages &mdash;
 * Spring Boot 4 disables bean-definition overriding by default, so two
 * {@code @EnableJpaRepositories} registrations would collide on the same
 * {@code postalCodesJpaRepository} bean. The main class is loaded only at
 * runtime, so it never enters a test-slice context and the collision is
 * impossible.
 */
@SpringBootApplication(scanBasePackages = "com.digalco.erp")
@EnableJpaRepositories(basePackages = {
        "com.digalco.erp.shared.infrastructure",
        "com.digalco.erp.customer.infrastructure.external.wingest.repository"
})
@EntityScan(basePackages = {
        "com.digalco.erp.shared.infrastructure",
        "com.digalco.erp.customer.infrastructure.external.wingest.entity"
})
public class ErpBridgeApplication {

    public static void main(String[] args) {
        SpringApplication.run(ErpBridgeApplication.class, args);
    }
}
