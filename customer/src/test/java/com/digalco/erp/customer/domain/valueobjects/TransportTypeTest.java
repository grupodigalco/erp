package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("TransportType enum")
class TransportTypeTest {

    @Test
    @DisplayName("declares exactly two values: PAID, DUE")
    void declaresTwoValues() {
        assertThat(TransportType.values())
                .containsExactly(
                        TransportType.PAID,
                        TransportType.DUE);
    }

}
