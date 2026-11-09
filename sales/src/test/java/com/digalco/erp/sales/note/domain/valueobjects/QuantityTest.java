package com.digalco.erp.sales.note.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Quantity value object")
class QuantityTest {

    @Test
    @DisplayName("create with a positive quantity scales the value to three decimals")
    void create_with_a_positive_quantity_scales_the_value_to_three_decimals() {
        assertThat(Quantity.create(new BigDecimal("2.5")).value()).isEqualByComparingTo("2.500");
    }

    @Test
    @DisplayName("create with a negative quantity is accepted because the sign belongs to the document")
    void create_with_a_negative_quantity_is_accepted() {
        assertThat(Quantity.create(new BigDecimal("-1")).value()).isEqualByComparingTo("-1.000");
    }

    @Test
    @DisplayName("create with a zero quantity is rejected")
    void create_with_a_zero_quantity_is_rejected() {
        assertThatThrownBy(() -> Quantity.create(BigDecimal.ZERO))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must not be zero");
    }

    @Test
    @DisplayName("create with a null quantity is rejected")
    void create_with_a_null_quantity_is_rejected() {
        assertThatThrownBy(() -> Quantity.create(null))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must not be null");
    }

    @Test
    @DisplayName("create with more than three decimals is rejected")
    void create_with_more_than_three_decimals_is_rejected() {
        assertThatThrownBy(() -> Quantity.create(new BigDecimal("1.0001")))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("more than 3 decimals");
    }
}
