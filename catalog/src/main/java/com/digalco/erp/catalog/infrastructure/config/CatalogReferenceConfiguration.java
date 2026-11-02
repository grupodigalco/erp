package com.digalco.erp.catalog.infrastructure.config;

import com.digalco.erp.catalog.application.ports.ErpProductReferenceGateway;
import com.digalco.erp.catalog.application.usecase.LocateProductUseCase;
import com.digalco.erp.catalog.application.usecase.LocateProductUseCaseImpl;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnBean(ErpProductReferenceGateway.class)
public class CatalogReferenceConfiguration {

    @Bean
    public LocateProductUseCase locateProductUseCase(ErpProductReferenceGateway gateway) {
        return new LocateProductUseCaseImpl(gateway);
    }
}
