package com.digalco.erp.customer.infrastructure.config;

import com.digalco.erp.customer.application.ports.ExternalCustomerRepository;
import com.digalco.erp.customer.application.usecase.SyncCustomerUseCase;
import com.digalco.erp.customer.application.usecase.SyncCustomerUseCaseImpl;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Spring wiring for the {@code customer} module's application layer.
 * <p>
 * The use case implementation lives in {@code application/usecase} with
 * NO Spring annotations (per ADR-002 §5: application depends only on
 * domain + ports). This configuration is the sole place where
 * {@link SyncCustomerUseCaseImpl} gets instantiated — concrete
 * {@link ExternalCustomerRepository} beans (currently stubs; the JDBC
 * adapter lands in a later change) are injected here.
 */
@Configuration
public class CustomerConfiguration {

    @Bean
    public SyncCustomerUseCase syncCustomerUseCase(ExternalCustomerRepository repository) {
        return new SyncCustomerUseCaseImpl(repository);
    }
}