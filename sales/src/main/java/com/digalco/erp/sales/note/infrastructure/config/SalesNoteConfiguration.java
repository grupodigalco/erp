package com.digalco.erp.sales.note.infrastructure.config;

import com.digalco.erp.catalog.application.usecase.LocateProductUseCase;
import com.digalco.erp.customer.application.usecase.LocateCustomerUseCase;
import com.digalco.erp.sales.note.application.mapper.SalesNoteDtoMapper;
import com.digalco.erp.sales.note.application.ports.ErpSalesNoteAuditGateway;
import com.digalco.erp.sales.note.application.ports.ErpSalesNoteGateway;
import com.digalco.erp.sales.note.application.usecase.AuditSalesNoteBatchUseCase;
import com.digalco.erp.sales.note.application.usecase.AuditSalesNoteUseCase;
import com.digalco.erp.sales.note.application.usecase.DeleteSalesNoteUseCase;
import com.digalco.erp.sales.note.application.usecase.SalesNoteAuditor;
import com.digalco.erp.sales.note.application.usecase.SalesNotePaymentMethodResolver;
import com.digalco.erp.sales.note.application.usecase.SalesNotePostalCodeResolver;
import com.digalco.erp.sales.note.application.usecase.SyncSalesNoteUseCase;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnBean(ErpSalesNoteGateway.class)
public class SalesNoteConfiguration {

    @Bean
    public SalesNoteDtoMapper salesNoteDtoMapper() {
        return new SalesNoteDtoMapper();
    }

    @Bean
    public SalesNotePaymentMethodResolver salesNotePaymentMethodResolver(
            LocatePaymentMethodUseCase locatePaymentMethodUseCase) {
        return new SalesNotePaymentMethodResolver(locatePaymentMethodUseCase);
    }

    @Bean
    public SalesNotePostalCodeResolver salesNotePostalCodeResolver(LocatePostalCodeUseCase locatePostalCodeUseCase) {
        return new SalesNotePostalCodeResolver(locatePostalCodeUseCase);
    }

    @Bean
    public SyncSalesNoteUseCase syncSalesNoteUseCase(ErpSalesNoteGateway gateway, SalesNoteDtoMapper mapper,
                                                      LocateCustomerUseCase locateCustomerUseCase,
                                                      SalesNotePaymentMethodResolver paymentMethodResolver,
                                                      LocateProductUseCase locateProductUseCase,
                                                      SalesNotePostalCodeResolver postalCodeResolver) {
        return new SyncSalesNoteUseCase(gateway, mapper, locateCustomerUseCase, paymentMethodResolver,
                locateProductUseCase, postalCodeResolver);
    }

    @Bean
    public DeleteSalesNoteUseCase deleteSalesNoteUseCase(ErpSalesNoteGateway gateway) {
        return new DeleteSalesNoteUseCase(gateway);
    }

    // The audit beans exist only when the adapter of the ERP implements the audit port, so a
    // deployment without that adapter still starts.
    @Bean
    @ConditionalOnBean(ErpSalesNoteAuditGateway.class)
    public SalesNoteAuditor salesNoteAuditor(ErpSalesNoteAuditGateway gateway,
                                              SalesNotePaymentMethodResolver paymentMethodResolver,
                                              SalesNotePostalCodeResolver postalCodeResolver) {
        return new SalesNoteAuditor(gateway, paymentMethodResolver, postalCodeResolver);
    }

    @Bean
    @ConditionalOnBean(ErpSalesNoteAuditGateway.class)
    public AuditSalesNoteUseCase auditSalesNoteUseCase(SalesNoteAuditor auditor, SalesNoteDtoMapper mapper) {
        return new AuditSalesNoteUseCase(auditor, mapper);
    }

    @Bean
    @ConditionalOnBean(ErpSalesNoteAuditGateway.class)
    public AuditSalesNoteBatchUseCase auditSalesNoteBatchUseCase(SalesNoteAuditor auditor, SalesNoteDtoMapper mapper,
                                                                 ErpSalesNoteAuditGateway gateway) {
        return new AuditSalesNoteBatchUseCase(auditor, mapper, gateway);
    }
}
