package com.digalco.erp.purchase.infrastructure.config;

import com.digalco.erp.purchase.application.ports.ErpPurchaseNoteGateway;
import com.digalco.erp.purchase.application.usecase.DeletePurchaseNoteUseCase;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnBean(ErpPurchaseNoteGateway.class)
public class PurchaseNoteDeleteConfiguration {

    @Bean
    public DeletePurchaseNoteUseCase deletePurchaseNoteUseCase(ErpPurchaseNoteGateway gateway) {
        return new DeletePurchaseNoteUseCase(gateway);
    }
}
