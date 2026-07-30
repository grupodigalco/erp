package com.digalco.erp.app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Spring Boot entry point. The single {@code @SpringBootApplication} of the
 * bridge; lives in the {@code app} module to avoid auto-configuration conflicts
 * (see ADR-002 §4.1).
 * <p>
 * {@code scanBasePackages} widens component discovery to every business module
 * under {@code com.digalco.erp}, so any {@code @Component} / {@code @Service} /
 * {@code @RestController} declared in a sibling module is picked up here.
 */
@SpringBootApplication(scanBasePackages = "com.digalco.erp")
public class ErpBridgeApplication {

    public static void main(String[] args) {
        SpringApplication.run(ErpBridgeApplication.class, args);
    }
}
