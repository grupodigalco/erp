package com.digalco.erp.customer.application.ports;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ErpCustomerGateway (write port — interface segregation)")
class ErpCustomerGatewayTest {

    @Test
    @DisplayName("declares only 'save' — the write port exposes no read operation")
    void writePortDeclaresOnlySave() {
        assertThat(ErpCustomerGateway.class.getDeclaredMethods())
                .extracting(Method::getName)
                .containsExactly("save");
    }
}
