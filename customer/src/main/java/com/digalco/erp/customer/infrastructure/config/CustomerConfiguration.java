package com.digalco.erp.customer.infrastructure.config;

import com.digalco.erp.customer.application.ports.CifValidatorPort;
import com.digalco.erp.customer.application.ports.ErpCustomerGateway;
import com.digalco.erp.customer.application.ports.ErpCustomerReferenceGateway;
import com.digalco.erp.customer.application.ports.PaymentDaysValidatorPort;
import com.digalco.erp.customer.application.usecase.CustomerLocator;
import com.digalco.erp.customer.application.usecase.LocateCustomerUseCase;
import com.digalco.erp.customer.application.usecase.SyncCustomerUseCase;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnBean(ErpCustomerGateway.class)
public class CustomerConfiguration {

    @Bean
    public SyncCustomerUseCase syncCustomerUseCase(
            ErpCustomerGateway gateway,
            CifValidatorPort cifValidator,
            PaymentDaysValidatorPort paymentDaysValidator,
            LocatePaymentMethodUseCase locatePaymentMethodUseCase,
            LocatePostalCodeUseCase locatePostalCodeUseCase) {
        return new SyncCustomerUseCase(
                gateway,
                cifValidator,
                paymentDaysValidator,
                locatePaymentMethodUseCase,
                locatePostalCodeUseCase);
    }

    @Bean
    public LocateCustomerUseCase locateCustomerUseCase(ErpCustomerReferenceGateway gateway) {
        return new CustomerLocator(gateway);
    }
}
