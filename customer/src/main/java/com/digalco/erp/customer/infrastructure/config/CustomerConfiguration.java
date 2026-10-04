package com.digalco.erp.customer.infrastructure.config;

import com.digalco.erp.customer.application.ports.ErpCustomerGateway;
import com.digalco.erp.customer.application.usecase.SyncCustomerUseCase;
import com.digalco.erp.customer.application.usecase.SyncCustomerUseCaseImpl;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnBean(ErpCustomerGateway.class)
public class CustomerConfiguration {

    @Bean
    public SyncCustomerUseCase syncCustomerUseCase(ErpCustomerGateway gateway) {
        return new SyncCustomerUseCaseImpl(gateway);
    }
}