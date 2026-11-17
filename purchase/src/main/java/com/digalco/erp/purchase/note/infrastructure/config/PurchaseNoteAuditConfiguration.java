package com.digalco.erp.purchase.note.infrastructure.config;

import com.digalco.erp.purchase.note.application.mapper.PurchaseNoteDtoMapper;
import com.digalco.erp.purchase.note.application.ports.ErpPurchaseNoteAuditGateway;
import com.digalco.erp.purchase.note.application.usecase.AuditPurchaseNoteBatchUseCase;
import com.digalco.erp.purchase.note.application.usecase.AuditPurchaseNoteUseCase;
import com.digalco.erp.purchase.note.application.usecase.PurchaseNoteAuditor;
import com.digalco.erp.purchase.note.application.usecase.PurchaseNotePaymentMethodResolver;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnBean(ErpPurchaseNoteAuditGateway.class)
public class PurchaseNoteAuditConfiguration {

    @Bean
    public PurchaseNoteAuditor purchaseNoteAuditor(ErpPurchaseNoteAuditGateway gateway,
                                                   PurchaseNotePaymentMethodResolver paymentMethodResolver) {
        return new PurchaseNoteAuditor(gateway, paymentMethodResolver);
    }

    @Bean
    public AuditPurchaseNoteUseCase auditPurchaseNoteUseCase(PurchaseNoteAuditor auditor,
                                                             PurchaseNoteDtoMapper mapper) {
        return new AuditPurchaseNoteUseCase(auditor, mapper);
    }

    @Bean
    public AuditPurchaseNoteBatchUseCase auditPurchaseNoteBatchUseCase(PurchaseNoteAuditor auditor,
                                                                       ErpPurchaseNoteAuditGateway gateway,
                                                                       PurchaseNoteDtoMapper mapper) {
        return new AuditPurchaseNoteBatchUseCase(auditor, gateway, mapper);
    }
}
