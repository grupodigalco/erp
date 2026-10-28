package com.digalco.erp.sales.note.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("LineNumber value object")
class LineNumberTest {

    @Test
    @DisplayName("create with a positive value keeps the value")
    void create_with_a_positive_value_keeps_the_value() {
        assertThat(LineNumber.create(7).value()).isEqualTo(7);
    }

    @Test
    @DisplayName("create with zero is rejected")
    void create_with_zero_is_rejected() {
        assertThatThrownBy(() -> LineNumber.create(0))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must be greater than 0");
    }

    @Test
    @DisplayName("create with a negative value is rejected")
    void create_with_a_negative_value_is_rejected() {
        assertThatThrownBy(() -> LineNumber.create(-3))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must be greater than 0");
    }

    @Test
    @DisplayName("compare to orders by value")
    void compare_to_orders_by_value() {
        assertThat(LineNumber.create(2)).isLessThan(LineNumber.create(10));
        assertThat(LineNumber.create(10)).isGreaterThan(LineNumber.create(2));
        assertThat(LineNumber.create(5)).isEqualByComparingTo(LineNumber.create(5));
    }
}
