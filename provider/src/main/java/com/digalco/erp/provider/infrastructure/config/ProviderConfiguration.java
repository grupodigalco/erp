package com.digalco.erp.provider.infrastructure.config;

import com.digalco.erp.provider.application.ports.CifValidatorPort;
import com.digalco.erp.provider.application.ports.ErpProviderGateway;
import com.digalco.erp.provider.application.ports.ErpProviderReferenceGateway;
import com.digalco.erp.provider.application.ports.PaymentDaysValidatorPort;
import com.digalco.erp.provider.application.usecase.LocateProviderUseCase;
import com.digalco.erp.provider.application.usecase.LocateProviderUseCaseImpl;
import com.digalco.erp.provider.application.usecase.SyncProviderUseCase;
import com.digalco.erp.provider.application.usecase.SyncProviderUseCaseImpl;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnBean(ErpProviderGateway.class)
public class ProviderConfiguration {

    @Bean
    public SyncProviderUseCase syncProviderUseCase(
            ErpProviderGateway gateway,
            CifValidatorPort cifValidator,
            PaymentDaysValidatorPort paymentDaysValidator,
            LocatePaymentMethodUseCase locatePaymentMethodUseCase,
            LocatePostalCodeUseCase locatePostalCodeUseCase) {
        return new SyncProviderUseCaseImpl(
                gateway,
                cifValidator,
                paymentDaysValidator,
                locatePaymentMethodUseCase,
                locatePostalCodeUseCase);
    }

    @Bean
    public LocateProviderUseCase locateProviderUseCase(ErpProviderReferenceGateway gateway) {
        return new LocateProviderUseCaseImpl(gateway);
    }
}
