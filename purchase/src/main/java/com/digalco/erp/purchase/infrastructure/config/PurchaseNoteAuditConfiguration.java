package com.digalco.erp.purchase.infrastructure.config;

import com.digalco.erp.purchase.application.ports.ErpPurchaseNoteAuditGateway;
import com.digalco.erp.purchase.application.ports.ErpPurchasePaymentMethodReferenceGateway;
import com.digalco.erp.purchase.application.usecase.AuditPurchaseNoteBatchUseCase;
import com.digalco.erp.purchase.application.usecase.AuditPurchaseNoteUseCase;
import com.digalco.erp.purchase.application.usecase.PurchaseNoteAuditor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnBean(ErpPurchaseNoteAuditGateway.class)
public class PurchaseNoteAuditConfiguration {

    @Bean
    public PurchaseNoteAuditor purchaseNoteAuditor(ErpPurchaseNoteAuditGateway gateway,
                                                   ErpPurchasePaymentMethodReferenceGateway paymentMethodReference) {
        return new PurchaseNoteAuditor(gateway, paymentMethodReference);
    }

    @Bean
    public AuditPurchaseNoteUseCase auditPurchaseNoteUseCase(PurchaseNoteAuditor auditor) {
        return new AuditPurchaseNoteUseCase(auditor);
    }

    @Bean
    public AuditPurchaseNoteBatchUseCase auditPurchaseNoteBatchUseCase(PurchaseNoteAuditor auditor,
                                                                       ErpPurchaseNoteAuditGateway gateway) {
        return new AuditPurchaseNoteBatchUseCase(auditor, gateway);
    }
}
