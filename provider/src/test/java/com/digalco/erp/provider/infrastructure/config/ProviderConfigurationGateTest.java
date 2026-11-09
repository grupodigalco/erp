package com.digalco.erp.provider.infrastructure.config;

import com.digalco.erp.provider.application.ports.CifValidatorPort;
import com.digalco.erp.provider.application.ports.ErpProviderGateway;
import com.digalco.erp.provider.application.ports.ErpProviderReferenceGateway;
import com.digalco.erp.provider.application.ports.PaymentDaysValidatorPort;
import com.digalco.erp.provider.application.usecase.LocateProviderUseCase;
import com.digalco.erp.provider.application.usecase.SyncProviderUseCase;
import com.digalco.erp.provider.application.usecase.SyncProviderUseCaseImpl;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

@DisplayName("ProviderConfiguration — @ConditionalOnBean(ErpProviderGateway) gate")
class ProviderConfigurationGateTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(ProviderConfiguration.class)
            .withBean(ErpProviderGateway.class, () -> mock(ErpProviderGateway.class))
            .withBean(ErpProviderReferenceGateway.class, () -> mock(ErpProviderReferenceGateway.class))
            .withBean(CifValidatorPort.class, () -> mock(CifValidatorPort.class))
            .withBean(PaymentDaysValidatorPort.class, () -> mock(PaymentDaysValidatorPort.class))
            .withBean(LocatePaymentMethodUseCase.class, () -> mock(LocatePaymentMethodUseCase.class))
            .withBean(LocatePostalCodeUseCase.class, () -> mock(LocatePostalCodeUseCase.class));

    @Nested
    @DisplayName("dormant state — no ErpProviderGateway bean in the context")
    class DormantState {

        private final ApplicationContextRunner dormantRunner = new ApplicationContextRunner()
                .withUserConfiguration(ProviderConfiguration.class)
                .withBean(CifValidatorPort.class, () -> mock(CifValidatorPort.class))
                .withBean(PaymentDaysValidatorPort.class, () -> mock(PaymentDaysValidatorPort.class))
                .withBean(LocatePaymentMethodUseCase.class, () -> mock(LocatePaymentMethodUseCase.class))
                .withBean(LocatePostalCodeUseCase.class, () -> mock(LocatePostalCodeUseCase.class));

        @Test
        @DisplayName("does not expose any SyncProviderUseCase bean")
        void syncProviderUseCaseBeanIsAbsent() {
            dormantRunner.run(context -> {
                assertThat(context).doesNotHaveBean(SyncProviderUseCase.class);
                assertThat(context).doesNotHaveBean("syncProviderUseCase");
            });
        }

        @Test
        @DisplayName("does not register ProviderConfiguration itself as a bean")
        void configurationClassIsNotRegistered() {
            dormantRunner.run(context ->
                    assertThat(context).doesNotHaveBean(ProviderConfiguration.class));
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
    @DisplayName("active state — an ErpProviderGateway bean is in the context")
    class ActiveState {

        @Test
        @DisplayName("exposes a single SyncProviderUseCase bean named 'syncProviderUseCase'")
        void exposesSyncProviderUseCaseBean() {
            contextRunner.run(context -> {
                assertThat(context).hasSingleBean(SyncProviderUseCase.class);
                assertThat(context).hasBean("syncProviderUseCase");
            });
        }

        @Test
        @DisplayName("exposes a single LocateProviderUseCase bean named 'locateProviderUseCase'")
        void exposesLocateProviderUseCaseBean() {
            contextRunner.run(context -> {
                assertThat(context).hasSingleBean(LocateProviderUseCase.class);
                assertThat(context).hasBean("locateProviderUseCase");
            });
        }

        @Test
        @DisplayName("the exposed bean is the SyncProviderUseCaseImpl produced by the @Bean method")
        void exposedBeanIsTheUseCaseImpl() {
            contextRunner.run(context -> {
                SyncProviderUseCase bean = context.getBean(SyncProviderUseCase.class);
                assertThat(bean).isInstanceOf(SyncProviderUseCaseImpl.class);
            });
        }

        @Test
        @DisplayName("registers ProviderConfiguration itself as a bean (proof the @Configuration was processed)")
        void configurationClassIsRegistered() {
            contextRunner.run(context ->
                    assertThat(context).hasSingleBean(ProviderConfiguration.class));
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
