package com.digalco.erp.sales.note.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.digalco.erp.catalog.application.usecase.LocateProductUseCase;
import com.digalco.erp.customer.application.usecase.LocateCustomerUseCase;
import com.digalco.erp.sales.note.application.mapper.SalesNoteDtoMapper;
import com.digalco.erp.sales.note.application.ports.ErpSalesNoteGateway;
import com.digalco.erp.sales.note.application.usecase.SalesNotePostalCodeResolver;
import com.digalco.erp.sales.note.application.usecase.SyncSalesNoteUseCase;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

@DisplayName("SalesNoteConfiguration — @ConditionalOnBean(ErpSalesNoteGateway) gate")
class SalesNoteConfigurationGateTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(SalesNoteConfiguration.class)
            .withBean(ErpSalesNoteGateway.class, () -> mock(ErpSalesNoteGateway.class))
            .withBean(LocateCustomerUseCase.class, () -> mock(LocateCustomerUseCase.class))
            .withBean(LocatePaymentMethodUseCase.class, () -> mock(LocatePaymentMethodUseCase.class))
            .withBean(LocatePostalCodeUseCase.class, () -> mock(LocatePostalCodeUseCase.class))
            .withBean(LocateProductUseCase.class, () -> mock(LocateProductUseCase.class));

    @Nested
    @DisplayName("dormant state — no ErpSalesNoteGateway bean in the context")
    class DormantState {

        private final ApplicationContextRunner dormantRunner = new ApplicationContextRunner()
                .withUserConfiguration(SalesNoteConfiguration.class);

        @Test
        @DisplayName("does not expose any SyncSalesNoteUseCase bean")
        void syncSalesNoteUseCaseBeanIsAbsent() {
            dormantRunner.run(context -> {
                assertThat(context).doesNotHaveBean(SyncSalesNoteUseCase.class);
                assertThat(context).doesNotHaveBean("syncSalesNoteUseCase");
            });
        }

        @Test
        @DisplayName("does not expose any SalesNoteDtoMapper bean")
        void salesNoteDtoMapperBeanIsAbsent() {
            dormantRunner.run(context ->
                    assertThat(context).doesNotHaveBean(SalesNoteDtoMapper.class));
        }

        @Test
        @DisplayName("does not expose any SalesNotePostalCodeResolver bean")
        void salesNotePostalCodeResolverBeanIsAbsent() {
            dormantRunner.run(context ->
                    assertThat(context).doesNotHaveBean(SalesNotePostalCodeResolver.class));
        }

        @Test
        @DisplayName("starts without errors (the gate silently skips, not fails)")
        void contextStartsCleanly() {
            dormantRunner.run(context -> {
                assertThat(context).hasNotFailed();
                assertThat(context.getStartupFailure()).isNull();
            });
        }
    }

    @Nested
    @DisplayName("active state — an ErpSalesNoteGateway bean is in the context")
    class ActiveState {

        @Test
        @DisplayName("exposes a single SyncSalesNoteUseCase bean named 'syncSalesNoteUseCase'")
        void exposesSyncSalesNoteUseCaseBean() {
            contextRunner.run(context -> {
                assertThat(context).hasSingleBean(SyncSalesNoteUseCase.class);
                assertThat(context).hasBean("syncSalesNoteUseCase");
            });
        }

        @Test
        @DisplayName("exposes a single SalesNoteDtoMapper bean")
        void exposesSalesNoteDtoMapperBean() {
            contextRunner.run(context ->
                    assertThat(context).hasSingleBean(SalesNoteDtoMapper.class));
        }

        @Test
        @DisplayName("exposes a single SalesNotePostalCodeResolver bean")
        void exposesSalesNotePostalCodeResolverBean() {
            contextRunner.run(context -> {
                assertThat(context).hasSingleBean(SalesNotePostalCodeResolver.class);
                assertThat(context).hasBean("salesNotePostalCodeResolver");
            });
        }

        @Test
        @DisplayName("context starts without errors")
        void contextStartsCleanly() {
            contextRunner.run(context -> {
                assertThat(context).hasNotFailed();
                assertThat(context.getStartupFailure()).isNull();
            });
        }
    }
}
