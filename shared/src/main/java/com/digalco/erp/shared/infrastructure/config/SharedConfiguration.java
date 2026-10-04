package com.digalco.erp.shared.infrastructure.config;

import com.digalco.erp.shared.application.ports.ErpPaymentMethodGateway;
import com.digalco.erp.shared.application.ports.ErpPostalCodeGateway;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCaseImpl;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCaseImpl;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SharedConfiguration {

    @Bean
    public LocatePostalCodeUseCase locatePostalCodeUseCase(ErpPostalCodeGateway gateway) {
        return new LocatePostalCodeUseCaseImpl(gateway);
    }

    @Bean
    public LocatePaymentMethodUseCase locatePaymentMethodUseCase(ErpPaymentMethodGateway gateway) {
        return new LocatePaymentMethodUseCaseImpl(gateway);
    }
}

