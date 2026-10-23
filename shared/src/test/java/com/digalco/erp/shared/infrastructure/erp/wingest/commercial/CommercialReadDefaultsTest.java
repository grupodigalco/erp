package com.digalco.erp.shared.infrastructure.erp.wingest.commercial;

import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("CommercialReadDefaults (fallbacks de lectura sin columna origen)")
class CommercialReadDefaultsTest {

    @Test
    @DisplayName("El fallback de billingType es MONTHLY")
    void billing_type_default_is_monthly() {
        assertThat(CommercialReadDefaults.DEFAULT_BILLING_TYPE).isEqualTo(BillingType.MONTHLY);
    }

    @Test
    @DisplayName("El fallback de transportType es PAID")
    void transport_type_default_is_paid() {
        assertThat(CommercialReadDefaults.DEFAULT_TRANSPORT_TYPE).isEqualTo(TransportType.PAID);
    }
}
