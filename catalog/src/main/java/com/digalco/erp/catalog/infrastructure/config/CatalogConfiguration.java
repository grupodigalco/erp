package com.digalco.erp.catalog.infrastructure.config;

import com.digalco.erp.catalog.application.ports.ErpCatalogGateway;
import com.digalco.erp.catalog.application.usecase.SyncProductUseCase;
import com.digalco.erp.catalog.application.usecase.SyncProductUseCaseImpl;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnBean(ErpCatalogGateway.class)
public class CatalogConfiguration {

    @Bean
    public SyncProductUseCase syncProductUseCase(ErpCatalogGateway gateway) {
        return new SyncProductUseCaseImpl(gateway);
    }
}
