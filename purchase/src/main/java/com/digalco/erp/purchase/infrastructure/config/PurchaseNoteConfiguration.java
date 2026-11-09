package com.digalco.erp.purchase.infrastructure.config;

import com.digalco.erp.purchase.application.ports.ErpPaymentMethodReferenceGateway;
import com.digalco.erp.purchase.application.ports.ErpProductReferenceGateway;
import com.digalco.erp.purchase.application.ports.ErpProviderReferenceGateway;
import com.digalco.erp.purchase.application.ports.ErpPurchaseNoteGateway;
import com.digalco.erp.purchase.application.usecase.SyncPurchaseNoteUseCase;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnBean({ErpPurchaseNoteGateway.class, ErpProviderReferenceGateway.class,
        ErpPaymentMethodReferenceGateway.class, ErpProductReferenceGateway.class})
public class PurchaseNoteConfiguration {

    @Bean
    public SyncPurchaseNoteUseCase syncPurchaseNoteUseCase(ErpPurchaseNoteGateway gateway,
                                                            ErpProviderReferenceGateway providerValidation,
                                                            ErpPaymentMethodReferenceGateway paymentMethodValidation,
                                                            ErpProductReferenceGateway productValidation) {
        return new SyncPurchaseNoteUseCase(gateway, providerValidation, paymentMethodValidation, productValidation);
    }
}
