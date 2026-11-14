package com.digalco.erp.purchase.infrastructure.config;

import com.digalco.erp.purchase.application.mapper.PurchaseNoteDtoMapper;
import com.digalco.erp.purchase.application.ports.ErpPurchasePaymentMethodReferenceGateway;
import com.digalco.erp.purchase.application.ports.ErpPurchaseProductReferenceGateway;
import com.digalco.erp.purchase.application.ports.ErpPurchaseProviderReferenceGateway;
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

    // The mapper of the contract is a bean of the capability: the use case translates the
    // rehydrated aggregate into the DTO of the answer, exactly like the sales capability does.
    @Bean
    public PurchaseNoteDtoMapper purchaseNoteDtoMapper() {
        return new PurchaseNoteDtoMapper();
    }

    @Bean
    public SyncPurchaseNoteUseCase syncPurchaseNoteUseCase(ErpPurchaseNoteGateway gateway,
                                                            ErpPurchaseProviderReferenceGateway providerReference,
                                                            ErpPurchasePaymentMethodReferenceGateway paymentMethodReference,
                                                            ErpPurchaseProductReferenceGateway productReference,
                                                            PurchaseNoteDtoMapper mapper) {
        return new SyncPurchaseNoteUseCase(gateway, providerReference, paymentMethodReference, productReference,
                mapper);
    }
}
