package com.digalco.erp.app;

import com.digalco.erp.catalog.application.usecase.LocateProductUseCase;
import com.digalco.erp.customer.application.usecase.LocateCustomerUseCase;
import com.digalco.erp.sales.note.application.ports.ErpSalesNoteGateway;
import com.digalco.erp.sales.note.application.usecase.DeleteSalesNoteUseCase;
import com.digalco.erp.sales.note.application.usecase.SyncSalesNoteUseCase;
import com.digalco.erp.sales.note.infrastructure.config.SalesNoteConfiguration;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.gateway.WingestSalesNoteGateway;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.repository.WingestSalesNoteJpaRepository;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.repository.WingestSalesNoteLineJpaRepository;
import com.digalco.erp.shared.application.ports.ErpPaymentMethodGateway;
import com.digalco.erp.shared.infrastructure.config.SharedConfiguration;
import com.digalco.erp.shared.infrastructure.erp.wingest.counter.service.WingestCounterService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

@DisplayName("The sales note adapter is wired into the bean graph")
class ErpSalesNoteAdapterWiringTest {

    private static final String SELECTOR_PROPERTY = "erp.adapter";

    private static final String WINGEST = "wingest";

    private static final String SQLPYME = "sqlpyme";

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(WingestSalesNoteGateway.class, SalesNoteConfiguration.class,
                    SharedConfiguration.class)
            .withBean(WingestSalesNoteJpaRepository.class, () -> mock(WingestSalesNoteJpaRepository.class))
            .withBean(WingestSalesNoteLineJpaRepository.class, () -> mock(WingestSalesNoteLineJpaRepository.class))
            .withBean(ErpPaymentMethodGateway.class, () -> mock(ErpPaymentMethodGateway.class))
            .withBean(WingestCounterService.class, () -> mock(WingestCounterService.class))
            .withBean(LocateCustomerUseCase.class, () -> mock(LocateCustomerUseCase.class))
            .withBean(LocateProductUseCase.class, () -> mock(LocateProductUseCase.class));

    @Test
    @DisplayName("The wingest selector activates the sales note adapter")
    void wingestSelectorActivatesTheSalesNoteAdapter() {
        contextRunner
                .withPropertyValues(SELECTOR_PROPERTY + "=" + WINGEST)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(ErpSalesNoteGateway.class);
                    assertThat(context).hasSingleBean(WingestSalesNoteGateway.class);
                });
    }

    @Test
    @DisplayName("Another vendor selector does not activate the sales note adapter")
    void anotherVendorSelectorDoesNotActivateTheSalesNoteAdapter() {
        contextRunner
                .withPropertyValues(SELECTOR_PROPERTY + "=" + SQLPYME)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(WingestSalesNoteGateway.class);
                });
    }

    @Test
    @DisplayName("The sales note use case is published once the adapter is a bean")
    void theSalesNoteUseCaseIsPublishedOnceTheAdapterIsABean() {
        contextRunner
                .withPropertyValues(SELECTOR_PROPERTY + "=" + WINGEST)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(SyncSalesNoteUseCase.class);
                });
    }

    @Test
    @DisplayName("The sales note delete use case is published once the adapter is a bean")
    void theSalesNoteDeleteUseCaseIsPublishedOnceTheAdapterIsABean() {
        contextRunner
                .withPropertyValues(SELECTOR_PROPERTY + "=" + WINGEST)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(DeleteSalesNoteUseCase.class);
                });
    }
}
