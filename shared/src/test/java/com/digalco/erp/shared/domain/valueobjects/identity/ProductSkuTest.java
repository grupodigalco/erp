package com.digalco.erp.shared.domain.valueobjects.identity;

import com.digalco.erp.shared.domain.exception.InvalidProductSkuException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("ProductSku value object")
class ProductSkuTest {

    @Test
    @DisplayName("create with a valid sku keeps the value")
    void create_with_valid_value_keeps_the_value() {
        assertThat(ProductSku.create("SKU-001").value()).isEqualTo("SKU-001");
    }

    @Test
    @DisplayName("create with null value throws InvalidProductSkuException")
    void create_with_null_value_throws_invalid_product_sku_exception() {
        assertThatThrownBy(() -> ProductSku.create(null))
                .isInstanceOf(InvalidProductSkuException.class)
                .hasMessage("Invalid product sku 'null': must not be null");
    }

    @Test
    @DisplayName("create with blank value throws InvalidProductSkuException")
    void create_with_blank_value_throws_invalid_product_sku_exception() {
        assertThatThrownBy(() -> ProductSku.create("   "))
                .isInstanceOf(InvalidProductSkuException.class)
                .hasMessage("Invalid product sku '   ': must not be blank");
    }

    @Test
    @DisplayName("create with exactly twenty characters is valid")
    void create_with_twenty_characters_is_valid() {
        String value = "A".repeat(20);

        assertThat(ProductSku.create(value).value()).isEqualTo(value);
    }

    @Test
    @DisplayName("create with twenty one characters throws InvalidProductSkuException")
    void create_with_twenty_one_characters_throws_invalid_product_sku_exception() {
        assertThatThrownBy(() -> ProductSku.create("A".repeat(21)))
                .isInstanceOf(InvalidProductSkuException.class)
                .hasMessage("Invalid product sku '" + "A".repeat(21) + "': must not exceed 20 characters");
    }

    @Test
    @DisplayName("canonical constructor accepts null without validating")
    void canonical_constructor_accepts_null_without_validating() {
        assertThat(new ProductSku(null).value()).isNull();
    }

    @Test
    @DisplayName("canonical constructor accepts blank without validating")
    void canonical_constructor_accepts_blank_without_validating() {
        assertThat(new ProductSku("").value()).isEmpty();
    }

    @Test
    @DisplayName("canonical constructor accepts a too long value without validating")
    void canonical_constructor_accepts_too_long_value_without_validating() {
        assertThat(new ProductSku("A".repeat(21)).value()).hasSize(21);
    }
}
