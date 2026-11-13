package com.digalco.erp.shared.infrastructure.config;

import com.digalco.erp.shared.application.ports.ErpPaymentMethodGateway;
import com.digalco.erp.shared.application.strategy.PostalCodeLookupStrategy;
import com.digalco.erp.shared.application.strategy.PostalCodeLookupStrategyFactory;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import com.digalco.erp.shared.application.usecase.PaymentMethodLocator;
import com.digalco.erp.shared.application.usecase.PostalCodeLocator;
import com.digalco.erp.shared.application.usecase.PostalCodeProjectionResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class SharedConfiguration {

    @Bean
    public PostalCodeLookupStrategyFactory postalCodeLookupStrategyFactory(
            List<PostalCodeLookupStrategy> strategies) {
        return new PostalCodeLookupStrategyFactory(strategies);
    }

    @Bean
    public LocatePostalCodeUseCase locatePostalCodeUseCase(PostalCodeLookupStrategyFactory factory) {
        return new PostalCodeLocator(factory);
    }

    @Bean
    public PostalCodeProjectionResolver postalCodeProjectionResolver(LocatePostalCodeUseCase useCase) {
        return new PostalCodeProjectionResolver(useCase);
    }

    @Bean
    public LocatePaymentMethodUseCase locatePaymentMethodUseCase(ErpPaymentMethodGateway gateway) {
        return new PaymentMethodLocator(gateway);
    }
}
