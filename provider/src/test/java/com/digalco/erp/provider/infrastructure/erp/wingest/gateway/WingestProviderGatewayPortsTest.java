package com.digalco.erp.provider.infrastructure.erp.wingest.gateway;

import com.digalco.erp.provider.application.ports.ErpProviderGateway;
import com.digalco.erp.provider.application.ports.ErpProviderReferenceGateway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("WingestProviderGateway (port segregation)")
class WingestProviderGatewayPortsTest {

    @Test
    @DisplayName("implements the write port and the reference-read port")
    void adapterImplementsTheWritePortAndTheReferencePort() {
        assertThat(WingestProviderGateway.class).isAssignableTo(ErpProviderGateway.class);
        assertThat(WingestProviderGateway.class).isAssignableTo(ErpProviderReferenceGateway.class);
    }
}
