package com.digalco.erp.customer.infrastructure.http.controller;

import com.digalco.erp.customer.application.ports.CifValidatorPort;
import com.digalco.erp.customer.application.ports.ErpCustomerGateway;
import com.digalco.erp.customer.application.ports.ErpCustomerReferenceGateway;
import com.digalco.erp.customer.application.ports.PaymentDaysValidatorPort;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import com.digalco.erp.shared.infrastructure.http.RestDateSerializationConfiguration;
import com.digalco.erp.shared.infrastructure.security.ApplicationSecurityProperties;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Bean;

import static org.mockito.Mockito.mock;

@SpringBootApplication(scanBasePackages = {
        "com.digalco.erp.customer.infrastructure.http.controller",
        "com.digalco.erp.customer.infrastructure.config",
        "com.digalco.erp.shared.infrastructure.security",
        "com.digalco.erp.shared.infrastructure.http"
})
@EnableConfigurationProperties(ApplicationSecurityProperties.class)
@Import(RestDateSerializationConfiguration.class)
class CustomerTestApplication {

    @TestConfiguration
    static class UseCaseDependencies {
        @Bean
        ErpCustomerGateway erpCustomerGateway() {
            return mock(ErpCustomerGateway.class);
        }

        @Bean
        ErpCustomerReferenceGateway erpCustomerReferenceGateway() {
            return mock(ErpCustomerReferenceGateway.class);
        }

        @Bean
        CifValidatorPort cifValidatorPort() {
            return mock(CifValidatorPort.class);
        }

        @Bean
        PaymentDaysValidatorPort paymentDaysValidatorPort() {
            return mock(PaymentDaysValidatorPort.class);
        }

        @Bean
        LocatePaymentMethodUseCase locatePaymentMethodUseCase() {
            return mock(LocatePaymentMethodUseCase.class);
        }

        @Bean
        LocatePostalCodeUseCase locatePostalCodeUseCase() {
            return mock(LocatePostalCodeUseCase.class);
        }
    }
}