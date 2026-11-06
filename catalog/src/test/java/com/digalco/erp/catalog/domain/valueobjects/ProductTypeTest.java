package com.digalco.erp.catalog.domain.valueobjects;

import com.digalco.erp.catalog.domain.exception.InvalidProductTypeException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("ProductType enum")
class ProductTypeTest {

    @Test
    @DisplayName("declares exactly ten values in the catalog order")
    void declares_exactly_ten_values_in_the_catalog_order() {
        assertThat(ProductType.values()).containsExactly(
                ProductType.CATALOG,
                ProductType.SHOWCASE,
                ProductType.KIT,
                ProductType.PACK,
                ProductType.PAVA,
                ProductType.PROST,
                ProductType.RESIDUE,
                ProductType.SERVICE,
                ProductType.EXTENSION,
                ProductType.WARRANTY);
    }

    @Test
    @DisplayName("every constant travels as its own English name")
    void every_constant_travels_as_its_own_english_name() {
        assertThat(Arrays.stream(ProductType.values()).map(Enum::name))
                .containsExactly(
                        "CATALOG",
                        "SHOWCASE",
                        "KIT",
                        "PACK",
                        "PAVA",
                        "PROST",
                        "RESIDUE",
                        "SERVICE",
                        "EXTENSION",
                        "WARRANTY");
    }

    @Test
    @DisplayName("parse with an upper case value resolves the matching constant")
    void parse_with_upper_case_value_resolves_the_matching_constant() {
        assertThat(ProductType.parse("CATALOG")).isEqualTo(ProductType.CATALOG);
    }

    @Test
    @DisplayName("parse with a lower case value resolves the matching constant")
    void parse_with_lower_case_value_resolves_the_matching_constant() {
        assertThat(ProductType.parse("showcase")).isEqualTo(ProductType.SHOWCASE);
    }

    @Test
    @DisplayName("parse with null value throws InvalidProductTypeException")
    void parse_with_null_value_throws_invalid_product_type_exception() {
        assertThatThrownBy(() -> ProductType.parse(null))
                .isInstanceOf(InvalidProductTypeException.class)
                .hasMessage("Invalid product type 'null': must not be null");
    }

    @Test
    @DisplayName("parse with a blank value throws InvalidProductTypeException")
    void parse_with_blank_value_throws_invalid_product_type_exception() {
        assertThatThrownBy(() -> ProductType.parse("  "))
                .isInstanceOf(InvalidProductTypeException.class)
                .hasMessage("Invalid product type '  ': must not be blank");
    }

    @Test
    @DisplayName("parse with an unknown value throws InvalidProductTypeException")
    void parse_with_unknown_value_throws_invalid_product_type_exception() {
        assertThatThrownBy(() -> ProductType.parse("REFAJO"))
                .isInstanceOf(InvalidProductTypeException.class)
                .hasMessage("Invalid product type 'REFAJO': unknown product type");
    }

    @Test
    @DisplayName("parse with a legacy Spanish token throws InvalidProductTypeException")
    void parse_with_a_legacy_spanish_token_throws_invalid_product_type_exception() {
        assertThatThrownBy(() -> ProductType.parse("CATALOGO"))
                .isInstanceOf(InvalidProductTypeException.class)
                .hasMessage("Invalid product type 'CATALOGO': unknown product type");
    }

    @Test
    @DisplayName("every constant round-trips through parse and back to its name")
    void every_constant_round_trips_through_parse() {
        for (ProductType type : ProductType.values()) {
            assertThat(ProductType.parse(type.name())).isEqualTo(type);
        }
    }
}
