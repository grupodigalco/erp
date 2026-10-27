package com.digalco.erp.catalog.domain.valueobjects;

import com.digalco.erp.catalog.domain.exception.InvalidProductTypeException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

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
    @DisplayName("every constant exposes the Datom wire code it travels as")
    void every_constant_exposes_the_datom_wire_code() {
        assertThat(ProductType.CATALOG.code()).isEqualTo("CATALOGO");
        assertThat(ProductType.SHOWCASE.code()).isEqualTo("ESCAPARATE");
        assertThat(ProductType.KIT.code()).isEqualTo("KIT");
        assertThat(ProductType.PACK.code()).isEqualTo("PACK");
        assertThat(ProductType.PAVA.code()).isEqualTo("PAVA");
        assertThat(ProductType.PROST.code()).isEqualTo("PROST");
        assertThat(ProductType.RESIDUE.code()).isEqualTo("RESIDUO");
        assertThat(ProductType.SERVICE.code()).isEqualTo("SERVICIO");
        assertThat(ProductType.EXTENSION.code()).isEqualTo("AMPLIACION");
        assertThat(ProductType.WARRANTY.code()).isEqualTo("GARANTIA");
    }

    @Test
    @DisplayName("parse with an upper case value resolves the matching constant")
    void parse_with_upper_case_value_resolves_the_matching_constant() {
        assertThat(ProductType.parse("CATALOGO")).isEqualTo(ProductType.CATALOG);
    }

    @Test
    @DisplayName("parse with a lower case value resolves the matching constant")
    void parse_with_lower_case_value_resolves_the_matching_constant() {
        assertThat(ProductType.parse("escaparate")).isEqualTo(ProductType.SHOWCASE);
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
    @DisplayName("parse resolves against the wire code, not the constant name")
    void parse_resolves_against_the_wire_code_not_the_constant_name() {
        assertThatThrownBy(() -> ProductType.parse("CATALOG"))
                .isInstanceOf(InvalidProductTypeException.class)
                .hasMessage("Invalid product type 'CATALOG': unknown product type");
    }

    @Test
    @DisplayName("every constant round-trips through parse and back to its code")
    void every_constant_round_trips_through_parse() {
        for (ProductType type : ProductType.values()) {
            assertThat(ProductType.parse(type.code())).isEqualTo(type);
        }
    }
}
