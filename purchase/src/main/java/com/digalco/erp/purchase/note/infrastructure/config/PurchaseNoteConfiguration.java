package com.digalco.erp.purchase.note.infrastructure.config;

import com.digalco.erp.catalog.application.usecase.LocateProductUseCase;
import com.digalco.erp.purchase.note.application.mapper.PurchaseNoteDtoMapper;
import com.digalco.erp.purchase.note.application.ports.ErpPurchaseNoteGateway;
import com.digalco.erp.purchase.note.application.usecase.PurchaseNotePaymentMethodResolver;
import com.digalco.erp.purchase.note.application.usecase.SyncPurchaseNoteUseCase;
import com.digalco.erp.provider.application.usecase.LocateProviderUseCase;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// The capability of synchronising a purchase note exists as soon as the persistence adapter of the
// note exists. The payment method resolver is vendor neutral and unconditional, so it is not part
// of the condition: the endpoint no longer disappears when the active adapter changes.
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
                                                            LocateProviderUseCase locateProviderUseCase,
                                                            LocateProductUseCase locateProductUseCase,
                                                            PurchaseNotePaymentMethodResolver paymentMethodResolver,
                                                            PurchaseNoteDtoMapper mapper) {
        return new SyncPurchaseNoteUseCase(gateway, locateProviderUseCase, locateProductUseCase,
                paymentMethodResolver, mapper);
    }
}
