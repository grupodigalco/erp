package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("BillingType enum")
class BillingTypeTest {

    @Test
    @DisplayName("declares exactly four values: DAILY, WEEKLY, MONTHLY, DEPOSIT30")
    void declaresFourValues() {
        assertThat(BillingType.values())
                .containsExactly(
                        BillingType.DAILY,
                        BillingType.WEEKLY,
                        BillingType.MONTHLY,
                        BillingType.DEPOSIT30);
    }

}
