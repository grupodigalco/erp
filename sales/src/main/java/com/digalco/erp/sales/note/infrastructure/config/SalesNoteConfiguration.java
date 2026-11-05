package com.digalco.erp.sales.note.infrastructure.config;

import com.digalco.erp.catalog.application.usecase.LocateProductUseCase;
import com.digalco.erp.customer.application.usecase.LocateCustomerUseCase;
import com.digalco.erp.sales.note.application.mapper.SalesNoteDtoMapper;
import com.digalco.erp.sales.note.application.ports.ErpSalesNoteGateway;
import com.digalco.erp.sales.note.application.usecase.DeleteSalesNoteUseCase;
import com.digalco.erp.sales.note.application.usecase.SyncSalesNoteUseCase;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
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
    public SyncSalesNoteUseCase syncSalesNoteUseCase(ErpSalesNoteGateway gateway, SalesNoteDtoMapper mapper,
                                                      LocateCustomerUseCase locateCustomerUseCase,
                                                      LocatePaymentMethodUseCase locatePaymentMethodUseCase,
                                                      LocateProductUseCase locateProductUseCase) {
        return new SyncSalesNoteUseCase(gateway, mapper, locateCustomerUseCase, locatePaymentMethodUseCase,
                locateProductUseCase);
    }

    @Bean
    public DeleteSalesNoteUseCase deleteSalesNoteUseCase(ErpSalesNoteGateway gateway) {
        return new DeleteSalesNoteUseCase(gateway);
    }
}
