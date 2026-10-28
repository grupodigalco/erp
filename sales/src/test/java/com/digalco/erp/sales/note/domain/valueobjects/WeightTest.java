package com.digalco.erp.sales.note.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class WeightTest {

    @Test
    @DisplayName("create with a valid weight returns the weight scaled to three decimals")
    void create_with_valid_weight_returns_scaled_weight() {
        assertThat(Weight.create(new BigDecimal("12.5")).kilograms()).isEqualByComparingTo("12.500");
    }

    @Test
    @DisplayName("create with a null weight is rejected")
    void create_with_null_weight_is_rejected() {
        assertThatThrownBy(() -> Weight.create(null))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must not be null");
    }

    @Test
    @DisplayName("create with a zero weight is accepted")
    void create_with_zero_weight_is_accepted() {
        assertThat(Weight.create(BigDecimal.ZERO).kilograms()).isEqualByComparingTo("0.000");
    }

    @Test
    @DisplayName("create with a negative weight is rejected")
    void create_with_negative_weight_is_rejected() {
        assertThatThrownBy(() -> Weight.create(new BigDecimal("-1.0")))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must not be negative");
    }

    @Test
    @DisplayName("create with more than three decimals is rejected")
    void create_with_more_than_three_decimals_is_rejected() {
        assertThatThrownBy(() -> Weight.create(new BigDecimal("1.0001")))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("more than 3 decimals");
    }

    @Test
    @DisplayName("the zero constant holds zero kilograms")
    void the_zero_constant_holds_zero_kilograms() {
        assertThat(Weight.ZERO.kilograms()).isEqualByComparingTo("0.000");
    }
}
