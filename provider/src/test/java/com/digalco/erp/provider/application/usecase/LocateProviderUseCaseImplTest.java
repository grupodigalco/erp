package com.digalco.erp.provider.application.usecase;

import com.digalco.erp.provider.application.ports.ErpProviderReferenceGateway;
import com.digalco.erp.provider.testutil.Provider3366;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("LocateProviderUseCaseImpl (provider existence lookup)")
class LocateProviderUseCaseImplTest {

    private final ErpProviderReferenceGateway gateway = Mockito.mock(ErpProviderReferenceGateway.class);
    private final LocateProviderUseCase useCase = new LocateProviderUseCaseImpl(gateway);

    @Test
    @DisplayName("existsByCode returns true when the provider exists in the ERP")
    void existsByCodeReturnsTrueWhenProviderExists() {
        when(gateway.existsByCode(Code.create(Provider3366.CODE))).thenReturn(true);

        boolean result = useCase.existsByCode(Code.create(Provider3366.CODE));

        assertThat(result).isTrue();
        verify(gateway).existsByCode(Code.create(Provider3366.CODE));
    }

    @Test
    @DisplayName("existsByCode returns false when the provider does not exist in the ERP")
    void existsByCodeReturnsFalseWhenProviderDoesNotExist() {
        when(gateway.existsByCode(Code.create(9999999))).thenReturn(false);

        boolean result = useCase.existsByCode(Code.create(9999999));

        assertThat(result).isFalse();
        verify(gateway).existsByCode(Code.create(9999999));
    }
}
