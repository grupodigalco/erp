package com.digalco.erp.shared.domain.valueobjects.money;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.math.RoundingMode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("DecimalScales policy")
class DecimalScalesTest {

    @Test
    @DisplayName("the money scale is two decimals")
    void the_money_scale_is_two_decimals() {
        assertThat(DecimalScales.MONEY_SCALE).isEqualTo(2);
    }

    @Test
    @DisplayName("the column scale is the physical scale of the Wingest numeric(19,6) columns")
    void the_column_scale_is_the_physical_scale_of_the_wingest_columns() {
        assertThat(DecimalScales.COLUMN_SCALE).isEqualTo(6);
    }

    @Test
    @DisplayName("the single rounding mode is half up")
    void the_single_rounding_mode_is_half_up() {
        assertThat(DecimalScales.ROUNDING_MODE).isEqualTo(RoundingMode.HALF_UP);
    }

    @Test
    @DisplayName("scale rounds the value half up at the given scale")
    void scale_rounds_the_value_half_up_at_the_given_scale() {
        BigDecimal scaled = DecimalScales.scale(new BigDecimal("0.125"), DecimalScales.MONEY_SCALE);

        assertThat(scaled).isEqualByComparingTo("0.13");
        assertThat(scaled.scale()).isEqualTo(2);
    }

    @Test
    @DisplayName("scale keeps a null value null")
    void scale_keeps_a_null_value_null() {
        assertThat(DecimalScales.scale(null, DecimalScales.MONEY_SCALE)).isNull();
    }

    @Test
    @DisplayName("zero returns a zero with the given scale")
    void zero_returns_a_zero_with_the_given_scale() {
        BigDecimal zero = DecimalScales.zero(DecimalScales.COLUMN_SCALE);

        assertThat(zero).isEqualByComparingTo("0");
        assertThat(zero.scale()).isEqualTo(6);
    }
}
