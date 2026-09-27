package com.digalco.erp.shared.infrastructure.config;

import com.digalco.erp.shared.application.ports.ExternalPaymentMethodQuery;
import com.digalco.erp.shared.application.ports.ExternalPostalCodeQuery;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCaseImpl;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCaseImpl;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Spring wiring for cross-module use cases in the {@code shared} module.
 * <p>
 * Each cross-module use case is exposed as a {@code @Bean} with its
 * constructor-injected port. The runtime adapter is whichever
 * {@code @Component} on the classpath implements the port &mdash; today
 * the Wingest adapters ship as plain {@code @Component} (no conditional);
 * the deferred {@code wingest-postal-codes-adapter} and
 * {@code wingest-payment-methods-adapter} changes add the
 * {@code @ConditionalOnProperty} selection mechanism so a future SQLpyme
 * adapter can swap in without touching this file (per ADR-005 §2(c)).
 *
 * <h2>Why the use cases are NOT themselves {@code @Component}s</h2>
 *
 * Use cases live in {@code application/} per Clean Architecture &mdash;
 * no Spring annotations. This {@code @Configuration} class is the seam
 * where Spring enters the application layer: the beans are provided
 * here, not on the implementation classes themselves.
 */
@Configuration
public class SharedConfiguration {

    @Bean
    public LocatePostalCodeUseCase locatePostalCodeUseCase(ExternalPostalCodeQuery query) {
        return new LocatePostalCodeUseCaseImpl(query);
    }

    @Bean
    public LocatePaymentMethodUseCase locatePaymentMethodUseCase(ExternalPaymentMethodQuery query) {
        return new LocatePaymentMethodUseCaseImpl(query);
    }
}

