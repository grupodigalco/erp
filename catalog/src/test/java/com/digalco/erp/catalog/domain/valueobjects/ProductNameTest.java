package com.digalco.erp.catalog.domain.valueobjects;

import com.digalco.erp.shared.domain.valueobjects.name.InvalidNameException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("ProductName value object")
class ProductNameTest {

    @Test
    @DisplayName("create with a valid name keeps the value")
    void create_with_valid_value_keeps_the_value() {
        assertThat(ProductName.create("Router WiFi").value()).isEqualTo("Router WiFi");
    }

    @Test
    @DisplayName("create with null value throws InvalidNameException")
    void create_with_null_value_throws_invalid_name_exception() {
        assertThatThrownBy(() -> ProductName.create(null))
                .isInstanceOf(InvalidNameException.class)
                .hasMessage("Invalid productName: must be non-blank");
    }

    @Test
    @DisplayName("create with blank value throws InvalidNameException")
    void create_with_blank_value_throws_invalid_name_exception() {
        assertThatThrownBy(() -> ProductName.create("  "))
                .isInstanceOf(InvalidNameException.class)
                .hasMessage("Invalid productName: must be non-blank");
    }

    @Test
    @DisplayName("create trims the surrounding spaces of the value")
    void create_trims_surrounding_spaces() {
        assertThat(ProductName.create(" Router ").value()).isEqualTo("Router");
    }

    @Test
    @DisplayName("canonical constructor accepts null without validating")
    void canonical_constructor_accepts_null_without_validating() {
        assertThat(new ProductName(null).value()).isNull();
    }

    @Test
    @DisplayName("canonical constructor accepts blank without validating")
    void canonical_constructor_accepts_blank_without_validating() {
        assertThat(new ProductName("").value()).isEmpty();
    }

    @Test
    @DisplayName("canonical constructor does NOT trim — the bypass keeps the raw value")
    void canonical_constructor_does_not_trim() {
        assertThat(new ProductName(" Router ").value()).isEqualTo(" Router ");
    }
}
