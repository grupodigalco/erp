package com.digalco.erp.app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootApplication(scanBasePackages = "com.digalco.erp")
@EnableJpaRepositories(basePackages = {
        "com.digalco.erp.shared.infrastructure",
        "com.digalco.erp.customer.infrastructure.erp.wingest.repository",
        "com.digalco.erp.provider.infrastructure.erp.wingest.repository",
        "com.digalco.erp.catalog.infrastructure.erp.wingest.repository",
        "com.digalco.erp.sales.note.infrastructure.erp.wingest.repository",
        "com.digalco.erp.purchase.note.infrastructure.erp.wingest.repository"
})
@EntityScan(basePackages = {
        "com.digalco.erp.shared.infrastructure",
        "com.digalco.erp.customer.infrastructure.erp.wingest.entity",
        "com.digalco.erp.provider.infrastructure.erp.wingest.entity",
        "com.digalco.erp.catalog.infrastructure.erp.wingest.entity",
        "com.digalco.erp.sales.note.infrastructure.erp.wingest.entity",
        "com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity"
})
public class ErpBridgeApplication {

    public static void main(String[] args) {
        SpringApplication.run(ErpBridgeApplication.class, args);
    }
}
