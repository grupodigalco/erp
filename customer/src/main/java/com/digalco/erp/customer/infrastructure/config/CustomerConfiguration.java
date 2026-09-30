package com.digalco.erp.customer.infrastructure.config;

import com.digalco.erp.customer.application.ports.ErpCustomerGateway;
import com.digalco.erp.customer.application.usecase.SyncCustomerUseCase;
import com.digalco.erp.customer.application.usecase.SyncCustomerUseCaseImpl;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Spring wiring for the {@code customer} module's application layer.
 * <p>
 * The use case implementation lives in {@code application/usecase} with
 * NO Spring annotations (per ADR-002 §5: application depends only on
 * domain + ports). This configuration is the sole place where
 * {@link SyncCustomerUseCaseImpl} gets instantiated; the concrete
 * {@link ErpCustomerGateway} bean is supplied by an adapter under
 * {@code infrastructure/external/} (e.g. {@code wingest} for JDBC against
 * the current ERP Externo, {@code sqlpyme} for REST against the new one).
 * <p>
 * Which adapter is wired is decided by configuration
 * ({@code erp.customer.adapter}); only one adapter is active at a
 * time. Until the deferred {@code wingest-customer-adapter} change lands,
 * no {@link ErpCustomerGateway} bean exists on the classpath, so
 * the {@code @ConditionalOnBean} below keeps the entire {@code customer}
 * application-layer wiring dormant — the bridge boots without customer
 * endpoints. When that change ships and an adapter bean appears, this
 * configuration self-activates with no further edits here.
 * <p>
 * Reference-data lookups (postal code, payment method) no longer flow
 * through this configuration: they live behind the gateway port
 * (option B architecture). The {@code LocatePostalCodeUseCase} and
 * {@code LocatePaymentMethodUseCase} beans that
 * {@code SharedConfiguration} exports are injected directly by the
 * adapter when it is constructed.
 */
@Configuration
@ConditionalOnBean(ErpCustomerGateway.class)
public class CustomerConfiguration {

    @Bean
    public SyncCustomerUseCase syncCustomerUseCase(ErpCustomerGateway gateway) {
        return new SyncCustomerUseCaseImpl(gateway);
    }
}