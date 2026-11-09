package com.digalco.erp.customer.infrastructure.config;

import com.digalco.erp.customer.application.ports.CifValidatorPort;
import com.digalco.erp.customer.application.ports.ErpCustomerGateway;
import com.digalco.erp.customer.application.ports.ErpCustomerReferenceGateway;
import com.digalco.erp.customer.application.ports.PaymentDaysValidatorPort;
import com.digalco.erp.customer.application.usecase.LocateCustomerUseCase;
import com.digalco.erp.customer.application.usecase.SyncCustomerUseCase;
import com.digalco.erp.customer.application.usecase.SyncCustomerUseCaseImpl;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

@DisplayName("CustomerConfiguration — @ConditionalOnBean(ErpCustomerGateway) gate")
class CustomerConfigurationGateTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(CustomerConfiguration.class)
            .withBean(ErpCustomerGateway.class, () -> mock(ErpCustomerGateway.class))
            .withBean(ErpCustomerReferenceGateway.class, () -> mock(ErpCustomerReferenceGateway.class))
            .withBean(CifValidatorPort.class, () -> mock(CifValidatorPort.class))
            .withBean(PaymentDaysValidatorPort.class, () -> mock(PaymentDaysValidatorPort.class))
            .withBean(LocatePaymentMethodUseCase.class, () -> mock(LocatePaymentMethodUseCase.class))
            .withBean(LocatePostalCodeUseCase.class, () -> mock(LocatePostalCodeUseCase.class));

    @Nested
    @DisplayName("dormant state — no ErpCustomerGateway bean in the context")
    class DormantState {

        private final ApplicationContextRunner dormantRunner = new ApplicationContextRunner()
                .withUserConfiguration(CustomerConfiguration.class)
                .withBean(CifValidatorPort.class, () -> mock(CifValidatorPort.class))
                .withBean(PaymentDaysValidatorPort.class, () -> mock(PaymentDaysValidatorPort.class))
                .withBean(LocatePaymentMethodUseCase.class, () -> mock(LocatePaymentMethodUseCase.class))
                .withBean(LocatePostalCodeUseCase.class, () -> mock(LocatePostalCodeUseCase.class));

        @Test
        @DisplayName("does not expose any SyncCustomerUseCase bean")
        void syncCustomerUseCaseBeanIsAbsent() {
            dormantRunner.run(context -> {
                assertThat(context).doesNotHaveBean(SyncCustomerUseCase.class);
                assertThat(context).doesNotHaveBean("syncCustomerUseCase");
            });
        }

        @Test
        @DisplayName("does not register CustomerConfiguration itself as a bean")
        void configurationClassIsNotRegistered() {
            dormantRunner.run(context ->
                    assertThat(context).doesNotHaveBean(CustomerConfiguration.class));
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
    @DisplayName("active state — an ErpCustomerGateway bean is in the context")
    class ActiveState {

        @Test
        @DisplayName("exposes a single SyncCustomerUseCase bean named 'syncCustomerUseCase'")
        void exposesSyncCustomerUseCaseBean() {
            contextRunner.run(context -> {
                assertThat(context).hasSingleBean(SyncCustomerUseCase.class);
                assertThat(context).hasBean("syncCustomerUseCase");
            });
        }

        @Test
        @DisplayName("exposes a single LocateCustomerUseCase bean named 'locateCustomerUseCase'")
        void exposesLocateCustomerUseCaseBean() {
            contextRunner.run(context -> {
                assertThat(context).hasSingleBean(LocateCustomerUseCase.class);
                assertThat(context).hasBean("locateCustomerUseCase");
            });
        }

        @Test
        @DisplayName("the exposed bean is the SyncCustomerUseCaseImpl produced by the @Bean method")
        void exposedBeanIsTheUseCaseImpl() {
            contextRunner.run(context -> {
                SyncCustomerUseCase bean = context.getBean(SyncCustomerUseCase.class);
                assertThat(bean).isInstanceOf(SyncCustomerUseCaseImpl.class);
            });
        }

        @Test
        @DisplayName("registers CustomerConfiguration itself as a bean (proof the @Configuration was processed)")
        void configurationClassIsRegistered() {
            contextRunner.run(context ->
                    assertThat(context).hasSingleBean(CustomerConfiguration.class));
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