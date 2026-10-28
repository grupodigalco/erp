package com.digalco.erp.sales.note.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ExerciseTest {

    @Test
    @DisplayName("create with a year inside the accepted range returns the exercise")
    void create_with_year_inside_range_returns_exercise() {
        assertThat(Exercise.create(2024).value()).isEqualTo(2024);
    }

    @Test
    @DisplayName("create with a year below the accepted range is rejected")
    void create_with_year_below_range_is_rejected() {
        assertThatThrownBy(() -> Exercise.create(1899))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must be between 1900 and 2100");
    }

    @Test
    @DisplayName("create with a year above the accepted range is rejected")
    void create_with_year_above_range_is_rejected() {
        assertThatThrownBy(() -> Exercise.create(2101))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must be between 1900 and 2100");
    }
}
