package com.digalco.erp.provider.application.ports;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ErpProviderGateway (write port — interface segregation)")
class ErpProviderGatewayTest {

    @Test
    @DisplayName("declares only 'save' — the write port exposes no read operation")
    void writePortDeclaresOnlySave() {
        assertThat(ErpProviderGateway.class.getDeclaredMethods())
                .extracting(Method::getName)
                .containsExactly("save");
    }
}
