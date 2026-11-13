package com.digalco.erp.catalog.domain.valueobjects;

import com.digalco.erp.catalog.domain.exception.InvalidCategoryException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Category value object")
class CategoryTest {

    @Test
    @DisplayName("create with a valid category keeps the value")
    void create_with_valid_value_keeps_the_value() {
        assertThat(Category.create("Electrónica").value()).isEqualTo("Electrónica");
    }

    @Test
    @DisplayName("create with null value throws InvalidCategoryException")
    void create_with_null_value_throws_invalid_category_exception() {
        assertThatThrownBy(() -> Category.create(null))
                .isInstanceOf(InvalidCategoryException.class)
                .hasMessage("Invalid category 'null': must not be null");
    }

    @Test
    @DisplayName("create with blank value throws InvalidCategoryException")
    void create_with_blank_value_throws_invalid_category_exception() {
        assertThatThrownBy(() -> Category.create(" "))
                .isInstanceOf(InvalidCategoryException.class)
                .hasMessage("Invalid category ' ': must not be blank");
    }

    @Test
    @DisplayName("create trims the surrounding spaces of the value")
    void create_trims_surrounding_spaces() {
        assertThat(Category.create(" Electrónica ").value()).isEqualTo("Electrónica");
    }

    @Test
    @DisplayName("create with a blank value made of spaces only is rejected")
    void create_with_spaces_only_value_is_rejected() {
        assertThatThrownBy(() -> Category.create("   "))
                .isInstanceOf(InvalidCategoryException.class)
                .hasMessage("Invalid category '   ': must not be blank");
    }

    @Test
    @DisplayName("canonical constructor accepts null without validating")
    void canonical_constructor_accepts_null_without_validating() {
        assertThat(new Category(null).value()).isNull();
    }

    @Test
    @DisplayName("canonical constructor accepts blank without validating")
    void canonical_constructor_accepts_blank_without_validating() {
        assertThat(new Category("").value()).isEmpty();
    }

    @Test
    @DisplayName("canonical constructor does NOT trim — the bypass keeps the raw value")
    void canonical_constructor_does_not_trim() {
        assertThat(new Category(" Electrónica ").value()).isEqualTo(" Electrónica ");
    }
}
