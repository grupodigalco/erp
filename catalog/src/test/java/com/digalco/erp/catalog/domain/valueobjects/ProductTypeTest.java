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
                ProductType.CATALOGO,
                ProductType.ESCAPARATE,
                ProductType.KIT,
                ProductType.PACK,
                ProductType.PAVA,
                ProductType.PROST,
                ProductType.RESIDUO,
                ProductType.SERVICIO,
                ProductType.AMPLIACION,
                ProductType.GARANTIA);
    }

    @Test
    @DisplayName("parse with an upper case value resolves the matching constant")
    void parse_with_upper_case_value_resolves_the_matching_constant() {
        assertThat(ProductType.parse("CATALOGO")).isEqualTo(ProductType.CATALOGO);
    }

    @Test
    @DisplayName("parse with a lower case value resolves the matching constant")
    void parse_with_lower_case_value_resolves_the_matching_constant() {
        assertThat(ProductType.parse("escaparate")).isEqualTo(ProductType.ESCAPARATE);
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
}
