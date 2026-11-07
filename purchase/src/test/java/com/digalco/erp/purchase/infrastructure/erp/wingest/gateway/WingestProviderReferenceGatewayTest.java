package com.digalco.erp.purchase.infrastructure.erp.wingest.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.digalco.erp.provider.application.usecase.LocateProviderUseCase;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("WingestProviderReferenceGateway — the Wingest adapter of the provider reference port")
class WingestProviderReferenceGatewayTest {

    private final LocateProviderUseCase locateProviderUseCase = mock(LocateProviderUseCase.class);

    private final WingestProviderReferenceGateway gateway =
            new WingestProviderReferenceGateway(locateProviderUseCase);

    @Test
    @DisplayName("An existing provider answers true")
    void existsProvider_answers_true_for_an_existing_provider() {
        Code providerCode = Code.create(42);
        when(locateProviderUseCase.existsByCode(providerCode)).thenReturn(true);

        assertThat(gateway.existsProvider(providerCode)).isTrue();
    }

    @Test
    @DisplayName("A missing provider answers false")
    void existsProvider_answers_false_for_a_missing_provider() {
        Code providerCode = Code.create(42);
        when(locateProviderUseCase.existsByCode(providerCode)).thenReturn(false);

        assertThat(gateway.existsProvider(providerCode)).isFalse();
    }
}
