package com.digalco.erp.catalog.infrastructure.http.controller;

import com.digalco.erp.catalog.application.ports.ErpCatalogGateway;
import com.digalco.erp.catalog.application.usecase.SyncProductUseCase;
import com.digalco.erp.catalog.application.usecase.SyncProductUseCaseImpl;
import com.digalco.erp.shared.infrastructure.security.ApplicationSecurityProperties;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

import static org.mockito.Mockito.mock;

@SpringBootApplication(scanBasePackages = {
        "com.digalco.erp.shared.infrastructure.security",
        "com.digalco.erp.shared.infrastructure.http"
})
@EnableConfigurationProperties(ApplicationSecurityProperties.class)
class ProductTestApplication {

    @TestConfiguration
    static class UseCaseDependencies {
        @Bean
        ErpCatalogGateway erpCatalogGateway() {
            return mock(ErpCatalogGateway.class);
        }

        @Bean
        SyncProductUseCase syncProductUseCase(ErpCatalogGateway gateway) {
            return new SyncProductUseCaseImpl(gateway);
        }

        @Bean
        ProductController productController(SyncProductUseCase useCase) {
            return new ProductController(useCase);
        }
    }
}
