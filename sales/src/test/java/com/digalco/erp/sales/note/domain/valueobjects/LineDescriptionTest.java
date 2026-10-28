package com.digalco.erp.sales.note.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("LineDescription value object")
class LineDescriptionTest {

    @Test
    @DisplayName("create with a valid description keeps the value")
    void create_with_a_valid_description_keeps_the_value() {
        assertThat(LineDescription.create("Router WiFi 6").value()).isEqualTo("Router WiFi 6");
    }

    @Test
    @DisplayName("create with a null description is rejected")
    void create_with_a_null_description_is_rejected() {
        assertThatThrownBy(() -> LineDescription.create(null))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must not be null");
    }

    @Test
    @DisplayName("create with a blank description is rejected")
    void create_with_a_blank_description_is_rejected() {
        assertThatThrownBy(() -> LineDescription.create("   "))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must not be blank");
    }

    @Test
    @DisplayName("create with exactly two hundred and fifty characters is accepted")
    void create_with_exactly_two_hundred_and_fifty_characters_is_accepted() {
        String value = "A".repeat(250);

        assertThat(LineDescription.create(value).value()).hasSize(250);
    }

    @Test
    @DisplayName("create with more than two hundred and fifty characters is rejected")
    void create_with_more_than_two_hundred_and_fifty_characters_is_rejected() {
        assertThatThrownBy(() -> LineDescription.create("A".repeat(251)))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must not exceed 250 characters");
    }
}
