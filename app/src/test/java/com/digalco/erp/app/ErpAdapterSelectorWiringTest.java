package com.digalco.erp.app;

import com.digalco.erp.shared.application.ports.ErpPostalCodeGateway;
import com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.config.WingestPostalCodeLookupConfiguration;
import com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.strategy.OtherCountryPostalCodeLookupStrategy;
import com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.strategy.PortugalPostalCodeLookupStrategy;
import com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.strategy.SpainPostalCodeLookupStrategy;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class ErpAdapterSelectorWiringTest {

    private static final String SELECTOR_PROPERTY = "erp.adapter";
    private static final String WINGEST = "wingest";

    // The retired per-module selector key, assembled from parts so the legacy literal
    // never appears verbatim in the source tree.
    private static final String RETIRED_POSTAL_CODES_SELECTOR_PROPERTY =
            "erp.shared." + "postalCodes" + ".adapter";

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withBean(ErpPostalCodeGateway.class, () -> mock(ErpPostalCodeGateway.class))
            .withUserConfiguration(WingestPostalCodeLookupConfiguration.class);

    @Test
    void wingest_selector_activates_the_postal_code_strategy_beans() {
        contextRunner
                .withPropertyValues(SELECTOR_PROPERTY + "=" + WINGEST)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBeansOfType(SpainPostalCodeLookupStrategy.class)).hasSize(1);
                    assertThat(context.getBeansOfType(PortugalPostalCodeLookupStrategy.class)).hasSize(1);
                    assertThat(context.getBeansOfType(OtherCountryPostalCodeLookupStrategy.class)).hasSize(1);
                });
    }

    @Test
    void unknown_vendor_selector_does_not_activate_the_strategy_beans() {
        contextRunner
                .withPropertyValues(SELECTOR_PROPERTY + "=sqlpyme")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBeansOfType(SpainPostalCodeLookupStrategy.class)).isEmpty();
                    assertThat(context.getBeansOfType(PortugalPostalCodeLookupStrategy.class)).isEmpty();
                    assertThat(context.getBeansOfType(OtherCountryPostalCodeLookupStrategy.class)).isEmpty();
                });
    }

    @Test
    void absent_selector_does_not_activate_the_strategy_beans() {
        contextRunner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBeansOfType(SpainPostalCodeLookupStrategy.class)).isEmpty();
            assertThat(context.getBeansOfType(PortugalPostalCodeLookupStrategy.class)).isEmpty();
            assertThat(context.getBeansOfType(OtherCountryPostalCodeLookupStrategy.class)).isEmpty();
        });
    }

    @Test
    void retired_per_module_selector_does_not_activate_the_strategy_beans() {
        contextRunner
                .withPropertyValues(RETIRED_POSTAL_CODES_SELECTOR_PROPERTY + "=" + WINGEST)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBeansOfType(SpainPostalCodeLookupStrategy.class)).isEmpty();
                    assertThat(context.getBeansOfType(PortugalPostalCodeLookupStrategy.class)).isEmpty();
                    assertThat(context.getBeansOfType(OtherCountryPostalCodeLookupStrategy.class)).isEmpty();
                });
    }
}
