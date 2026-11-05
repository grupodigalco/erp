package com.digalco.erp.shared.domain.valueobjects.fiscal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ExerciseTest {

    @Test
    @DisplayName("create with a year written with two digits keeps the value as it was written")
    void create_with_two_digit_year_keeps_the_value_as_it_was_written() {
        assertThat(Exercise.create(26).value()).isEqualTo(26);
    }

    @Test
    @DisplayName("create with a year written with four digits keeps the value as it was written")
    void create_with_four_digit_year_keeps_the_value_as_it_was_written() {
        assertThat(Exercise.create(2026).value()).isEqualTo(2026);
    }

    @Test
    @DisplayName("create with the lowest and the highest year of each accepted format keeps the value as it was written")
    void create_with_the_boundaries_of_the_accepted_formats_keeps_the_value_as_it_was_written() {
        assertThat(Exercise.create(10).value()).isEqualTo(10);
        assertThat(Exercise.create(99).value()).isEqualTo(99);
        assertThat(Exercise.create(1000).value()).isEqualTo(1000);
        assertThat(Exercise.create(9999).value()).isEqualTo(9999);
    }

    @Test
    @DisplayName("create with a year just outside the accepted formats is rejected")
    void create_with_a_year_just_outside_the_accepted_formats_is_rejected() {
        assertThatThrownBy(() -> Exercise.create(0))
                .isInstanceOf(InvalidExerciseException.class)
                .hasMessageContaining("must have 2 or 4 digits");
        assertThatThrownBy(() -> Exercise.create(9))
                .isInstanceOf(InvalidExerciseException.class)
                .hasMessageContaining("must have 2 or 4 digits");
        assertThatThrownBy(() -> Exercise.create(100))
                .isInstanceOf(InvalidExerciseException.class)
                .hasMessageContaining("must have 2 or 4 digits");
        assertThatThrownBy(() -> Exercise.create(999))
                .isInstanceOf(InvalidExerciseException.class)
                .hasMessageContaining("must have 2 or 4 digits");
        assertThatThrownBy(() -> Exercise.create(10000))
                .isInstanceOf(InvalidExerciseException.class)
                .hasMessageContaining("must have 2 or 4 digits");
    }

    @Test
    @DisplayName("create with a year written with one digit is rejected")
    void create_with_one_digit_year_is_rejected() {
        assertThatThrownBy(() -> Exercise.create(7))
                .isInstanceOf(InvalidExerciseException.class)
                .hasMessageContaining("must have 2 or 4 digits");
    }

    @Test
    @DisplayName("create with a year written with three digits is rejected")
    void create_with_three_digit_year_is_rejected() {
        assertThatThrownBy(() -> Exercise.create(123))
                .isInstanceOf(InvalidExerciseException.class)
                .hasMessageContaining("must have 2 or 4 digits");
    }

    @Test
    @DisplayName("create with a year written with five digits is rejected")
    void create_with_five_digit_year_is_rejected() {
        assertThatThrownBy(() -> Exercise.create(20260))
                .isInstanceOf(InvalidExerciseException.class)
                .hasMessageContaining("must have 2 or 4 digits");
    }

    @Test
    @DisplayName("create with a negative year is rejected")
    void create_with_negative_year_is_rejected() {
        assertThatThrownBy(() -> Exercise.create(-1))
                .isInstanceOf(InvalidExerciseException.class)
                .hasMessageContaining("must have 2 or 4 digits");
    }
}
