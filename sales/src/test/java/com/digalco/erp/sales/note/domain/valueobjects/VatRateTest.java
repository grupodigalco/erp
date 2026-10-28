package com.digalco.erp.sales.note.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class VatRateTest {

    @Test
    @DisplayName("create with a valid rate returns the rate scaled to two decimals")
    void create_with_valid_rate_returns_scaled_rate() {
        assertThat(VatRate.create(new BigDecimal("21.0")).value()).isEqualByComparingTo("21.00");
    }

    @Test
    @DisplayName("zero returns the zero rate scaled to two decimals")
    void zero_returns_scaled_zero_rate() {
        assertThat(VatRate.zero().value()).isEqualByComparingTo("0.00");
    }

    @Test
    @DisplayName("create with a negative rate is rejected")
    void create_with_negative_rate_is_rejected() {
        assertThatThrownBy(() -> VatRate.create(new BigDecimal("-1.00")))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("negative");
    }

    @Test
    @DisplayName("create with a rate above 100 is rejected")
    void create_with_rate_above_100_is_rejected() {
        assertThatThrownBy(() -> VatRate.create(new BigDecimal("100.01")))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("above 100");
    }

    @Test
    @DisplayName("create with more than two decimals is rejected")
    void create_with_more_than_two_decimals_is_rejected() {
        assertThatThrownBy(() -> VatRate.create(new BigDecimal("21.000")))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("more than 2 decimals");
    }
}
