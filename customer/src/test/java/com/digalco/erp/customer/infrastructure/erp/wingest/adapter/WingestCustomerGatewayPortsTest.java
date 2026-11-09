package com.digalco.erp.customer.infrastructure.erp.wingest.adapter;

import com.digalco.erp.customer.application.ports.ErpCustomerGateway;
import com.digalco.erp.customer.application.ports.ErpCustomerReferenceGateway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("WingestCustomerGateway (port segregation)")
class WingestCustomerGatewayPortsTest {

    @Test
    @DisplayName("implements the write port and the reference-read port")
    void adapterImplementsTheWritePortAndTheReferencePort() {
        assertThat(WingestCustomerGateway.class).isAssignableTo(ErpCustomerGateway.class);
        assertThat(WingestCustomerGateway.class).isAssignableTo(ErpCustomerReferenceGateway.class);
    }
}
