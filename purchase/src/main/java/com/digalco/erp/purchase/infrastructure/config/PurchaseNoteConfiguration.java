package com.digalco.erp.purchase.infrastructure.config;

import com.digalco.erp.purchase.application.ports.ErpPaymentMethodReferenceGateway;
import com.digalco.erp.purchase.application.ports.ErpProductReferenceGateway;
import com.digalco.erp.purchase.application.ports.ErpProviderReferenceGateway;
import com.digalco.erp.purchase.application.ports.ErpPurchaseNoteGateway;
import com.digalco.erp.purchase.application.usecase.SyncPurchaseNoteUseCase;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// The capability of synchronising a purchase note exists as soon as the persistence adapter of the
// note exists. The three reference adapters are vendor neutral and unconditional (ADR-048), so
// they are not part of the condition: the endpoint no longer disappears when the active adapter
// changes.
@Configuration
@ConditionalOnBean(ErpPurchaseNoteGateway.class)
public class PurchaseNoteConfiguration {

    @Bean
    public SyncPurchaseNoteUseCase syncPurchaseNoteUseCase(ErpPurchaseNoteGateway gateway,
                                                            ErpProviderReferenceGateway providerValidation,
                                                            ErpPaymentMethodReferenceGateway paymentMethodValidation,
                                                            ErpProductReferenceGateway productValidation) {
        return new SyncPurchaseNoteUseCase(gateway, providerValidation, paymentMethodValidation, productValidation);
    }
}
