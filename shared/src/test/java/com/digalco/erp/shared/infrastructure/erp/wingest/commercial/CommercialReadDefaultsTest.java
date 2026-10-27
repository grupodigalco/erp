package com.digalco.erp.shared.infrastructure.erp.wingest.commercial;

import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("CommercialReadDefaults (read fallbacks with no source column)")
class CommercialReadDefaultsTest {

    @Test
    @DisplayName("The billingType fallback is MONTHLY")
    void billing_type_default_is_monthly() {
        assertThat(CommercialReadDefaults.DEFAULT_BILLING_TYPE).isEqualTo(BillingType.MONTHLY);
    }

    @Test
    @DisplayName("The transportType fallback is PAID")
    void transport_type_default_is_paid() {
        assertThat(CommercialReadDefaults.DEFAULT_TRANSPORT_TYPE).isEqualTo(TransportType.PAID);
    }
}
