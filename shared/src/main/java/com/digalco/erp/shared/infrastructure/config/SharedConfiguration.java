package com.digalco.erp.shared.infrastructure.config;

import com.digalco.erp.shared.application.ports.ErpPaymentMethodGateway;
import com.digalco.erp.shared.application.ports.ErpPostalCodeGateway;
import com.digalco.erp.shared.application.strategy.OtherCountryPostalCodeLookupStrategy;
import com.digalco.erp.shared.application.strategy.PortugalPostalCodeLookupStrategy;
import com.digalco.erp.shared.application.strategy.PostalCodeLookupStrategy;
import com.digalco.erp.shared.application.strategy.PostalCodeLookupStrategyFactory;
import com.digalco.erp.shared.application.strategy.SpainPostalCodeLookupStrategy;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCaseImpl;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCaseImpl;
import com.digalco.erp.shared.application.usecase.PostalCodeProjectionResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class SharedConfiguration {

    @Bean
    public SpainPostalCodeLookupStrategy spainPostalCodeLookupStrategy(ErpPostalCodeGateway gateway) {
        return new SpainPostalCodeLookupStrategy(gateway);
    }

    @Bean
    public PortugalPostalCodeLookupStrategy portugalPostalCodeLookupStrategy(ErpPostalCodeGateway gateway) {
        return new PortugalPostalCodeLookupStrategy(gateway);
    }

    @Bean
    public OtherCountryPostalCodeLookupStrategy otherCountryPostalCodeLookupStrategy(ErpPostalCodeGateway gateway) {
        return new OtherCountryPostalCodeLookupStrategy(gateway);
    }

    @Bean
    public PostalCodeLookupStrategyFactory postalCodeLookupStrategyFactory(
            List<PostalCodeLookupStrategy> strategies) {
        return new PostalCodeLookupStrategyFactory(strategies);
    }

    @Bean
    public LocatePostalCodeUseCase locatePostalCodeUseCase(PostalCodeLookupStrategyFactory factory) {
        return new LocatePostalCodeUseCaseImpl(factory);
    }

    @Bean
    public PostalCodeProjectionResolver postalCodeProjectionResolver(LocatePostalCodeUseCase useCase) {
        return new PostalCodeProjectionResolver(useCase);
    }

    @Bean
    public LocatePaymentMethodUseCase locatePaymentMethodUseCase(ErpPaymentMethodGateway gateway) {
        return new LocatePaymentMethodUseCaseImpl(gateway);
    }
}
