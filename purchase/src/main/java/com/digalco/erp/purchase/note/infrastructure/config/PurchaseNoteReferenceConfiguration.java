package com.digalco.erp.purchase.note.infrastructure.config;

import com.digalco.erp.purchase.note.application.usecase.PurchaseNotePaymentMethodResolver;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// The capability of resolving the payment method reference exists whatever the active vendor is:
// it delegates in the public application API of the module that owns the catalogue, so it touches
// no ERP table. Both purchase configurations (the sync and the audit) inject it without coupling
// to each other, which is why it lives in its own configuration and carries no vendor condition.
@Configuration
public class PurchaseNoteReferenceConfiguration {

    @Bean
    public PurchaseNotePaymentMethodResolver purchaseNotePaymentMethodResolver(
            LocatePaymentMethodUseCase locatePaymentMethodUseCase) {
        return new PurchaseNotePaymentMethodResolver(locatePaymentMethodUseCase);
    }
}
