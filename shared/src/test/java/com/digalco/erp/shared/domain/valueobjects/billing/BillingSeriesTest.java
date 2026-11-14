package com.digalco.erp.shared.domain.valueobjects.billing;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class BillingSeriesTest {

    @Test
    @DisplayName("the enum declares the three billing series of a sales note")
    void the_enum_declares_the_three_billing_series() {
        assertThat(BillingSeries.values())
                .containsExactly(BillingSeries.MAIN, BillingSeries.RECTIFYING, BillingSeries.REVERSE_CHARGE);
    }

    @Test
    @DisplayName("the wire token of a series is the name of its constant")
    void the_wire_token_of_a_series_is_the_name_of_its_constant() {
        assertThat(BillingSeries.MAIN.name()).isEqualTo("MAIN");
        assertThat(BillingSeries.RECTIFYING.name()).isEqualTo("RECTIFYING");
        assertThat(BillingSeries.REVERSE_CHARGE.name()).isEqualTo("REVERSE_CHARGE");
    }
}
