package com.digalco.erp.shared.infrastructure.config;

import com.digalco.erp.shared.application.ports.ExternalPostalCodeQuery;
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
 * the Wingest adapter ships as plain {@code @Component} (no conditional);
 * the deferred {@code wingest-postal-codes-adapter} change adds the
 * {@code @ConditionalOnProperty(name = "erp.shared.postalCodes.adapter",
 * havingValue = "wingest")} selection mechanism so a future SQLpyme adapter
 * can swap in without touching this file (per ADR-005 §2(c)).
 *
 * <h2>Why the use case is NOT itself a {@code @Component}</h2>
 *
 * The use case lives in {@code application/} per Clean Architecture &mdash;
 * no Spring annotations. This {@code @Configuration} class is the seam
 * where Spring enters the application layer: the bean is provided here,
 * not on the implementation class itself.
 */
@Configuration
public class SharedConfiguration {

    @Bean
    public LocatePostalCodeUseCase locatePostalCodeUseCase(ExternalPostalCodeQuery query) {
        return new LocatePostalCodeUseCaseImpl(query);
    }
}
