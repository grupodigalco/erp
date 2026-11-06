package com.digalco.erp.catalog.domain.entities;

import com.digalco.erp.catalog.domain.exception.InvalidProductException;
import com.digalco.erp.catalog.domain.valueobjects.Category;
import com.digalco.erp.shared.domain.valueobjects.fiscal.IntrastatCode;
import com.digalco.erp.catalog.domain.valueobjects.ProductName;
import com.digalco.erp.catalog.domain.valueobjects.ProductType;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import com.digalco.erp.shared.domain.valueobjects.temporal.WarrantyDays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Product aggregate")
class ProductTest {

    private static final ProductSku SKU = ProductSku.create("SKU-001");
    private static final ProductName NAME = ProductName.create("Router WiFi");
    private static final WarrantyDays WARRANTY = WarrantyDays.create(365);
    private static final Category CATEGORY = Category.create("Electrónica");
    private static final ProductType TYPE = ProductType.CATALOG;
    private static final ProductVatType VAT_TYPE = ProductVatType.STANDARD;

    @Test
    @DisplayName("create with a complete set of components builds the product")
    void create_with_complete_components_builds_the_product() {
        Product product = Product.create(SKU, NAME, "desc", WARRANTY, false, "notes", CATEGORY, TYPE, true,
                IntrastatCode.create("12345678"), VAT_TYPE);

        assertThat(product.sku()).isEqualTo(SKU);
        assertThat(product.name()).isEqualTo(NAME);
        assertThat(product.description()).isEqualTo("desc");
        assertThat(product.warrantyDays()).isEqualTo(WARRANTY);
        assertThat(product.obsolete()).isFalse();
        assertThat(product.notes()).isEqualTo("notes");
        assertThat(product.category()).isEqualTo(CATEGORY);
        assertThat(product.type()).isEqualTo(TYPE);
        assertThat(product.serialTracked()).isTrue();
        assertThat(product.intrastatCode().value()).isEqualTo("12345678");
        assertThat(product.vatType()).isEqualTo(VAT_TYPE);
    }

    @Test
    @DisplayName("create with a null sku throws InvalidProductException")
    void create_with_null_sku_throws_invalid_product_exception() {
        assertThatThrownBy(() -> Product.create(null, NAME, null, WARRANTY, false, null, CATEGORY, TYPE, false,
                IntrastatCode.create("1"), VAT_TYPE))
                .isInstanceOf(InvalidProductException.class)
                .hasMessage("Invalid product: 'sku' must not be null");
    }

    @Test
    @DisplayName("create with a null name throws InvalidProductException")
    void create_with_null_name_throws_invalid_product_exception() {
        assertThatThrownBy(() -> Product.create(SKU, null, null, WARRANTY, false, null, CATEGORY, TYPE, false,
                IntrastatCode.create("1"), VAT_TYPE))
                .isInstanceOf(InvalidProductException.class)
                .hasMessage("Invalid product: 'name' must not be null");
    }

    @Test
    @DisplayName("create with null warranty days throws InvalidProductException")
    void create_with_null_warranty_days_throws_invalid_product_exception() {
        assertThatThrownBy(() -> Product.create(SKU, NAME, null, null, false, null, CATEGORY, TYPE, false,
                IntrastatCode.create("1"), VAT_TYPE))
                .isInstanceOf(InvalidProductException.class)
                .hasMessage("Invalid product: 'warrantyDays' must not be null");
    }

    @Test
    @DisplayName("create with a null category throws InvalidProductException")
    void create_with_null_category_throws_invalid_product_exception() {
        assertThatThrownBy(() -> Product.create(SKU, NAME, null, WARRANTY, false, null, null, TYPE, false,
                IntrastatCode.create("1"), VAT_TYPE))
                .isInstanceOf(InvalidProductException.class)
                .hasMessage("Invalid product: 'category' must not be null");
    }

    @Test
    @DisplayName("create with a null type throws InvalidProductException")
    void create_with_null_type_throws_invalid_product_exception() {
        assertThatThrownBy(() -> Product.create(SKU, NAME, null, WARRANTY, false, null, CATEGORY, null, false,
                IntrastatCode.create("1"), VAT_TYPE))
                .isInstanceOf(InvalidProductException.class)
                .hasMessage("Invalid product: 'type' must not be null");
    }

    @Test
    @DisplayName("create with a null intrastat code throws InvalidProductException")
    void create_with_null_intrastat_code_throws_invalid_product_exception() {
        assertThatThrownBy(() -> Product.create(SKU, NAME, null, WARRANTY, false, null, CATEGORY, TYPE, false,
                null, VAT_TYPE))
                .isInstanceOf(InvalidProductException.class)
                .hasMessage("Invalid product: 'intrastatCode' must not be null");
    }

    @Test
    @DisplayName("create with a null vat type throws InvalidProductException")
    void create_with_null_vat_type_throws_invalid_product_exception() {
        assertThatThrownBy(() -> Product.create(SKU, NAME, null, WARRANTY, false, null, CATEGORY, TYPE, false,
                IntrastatCode.create("1"), null))
                .isInstanceOf(InvalidProductException.class)
                .hasMessage("Invalid product: 'vatType' must not be null");
    }

    @Test
    @DisplayName("create without description and notes is valid")
    void create_without_description_and_notes_is_valid() {
        Product product = Product.create(SKU, NAME, null, WARRANTY, false, null, CATEGORY, TYPE, false,
                IntrastatCode.create("1"), VAT_TYPE);

        assertThat(product.description()).isNull();
        assertThat(product.notes()).isNull();
    }

    @Test
    @DisplayName("canonical constructor accepts null components without validating")
    void canonical_constructor_accepts_null_components_without_validating() {
        Product product = new Product(null, null, null, null, false, null, null, null, false, null, null);

        assertThat(product.sku()).isNull();
        assertThat(product.type()).isNull();
        assertThat(product.vatType()).isNull();
    }

    @Test
    @DisplayName("two products with the same sku are equal")
    void two_products_with_the_same_sku_are_equal() {
        Product one = Product.create(SKU, NAME, "a", WARRANTY, false, null, CATEGORY, TYPE, false,
                IntrastatCode.create("1"), VAT_TYPE);
        Product other = Product.create(ProductSku.create("SKU-001"), ProductName.create("Otro nombre"), "b",
                WarrantyDays.create(0), true, "x", Category.create("Otros"), ProductType.KIT, true,
                IntrastatCode.create("2"), ProductVatType.REDUCED);

        assertThat(one).isEqualTo(other);
        assertThat(one).hasSameHashCodeAs(other);
    }

    @Test
    @DisplayName("two products with different skus are not equal")
    void two_products_with_different_skus_are_not_equal() {
        Product one = Product.create(SKU, NAME, null, WARRANTY, false, null, CATEGORY, TYPE, false,
                IntrastatCode.create("1"), VAT_TYPE);
        Product other = Product.create(ProductSku.create("SKU-002"), NAME, null, WARRANTY, false, null, CATEGORY, TYPE,
                false, IntrastatCode.create("1"), VAT_TYPE);

        assertThat(one).isNotEqualTo(other);
    }

    @Test
    @DisplayName("toString does not throw when components are null")
    void to_string_does_not_throw_when_components_are_null() {
        Product product = new Product(null, null, null, null, true, null, null, null, false, null, null);

        assertThat(product.toString()).isEqualTo("Product{sku=null, name=null, type=null, category=null, obsolete=true}");
    }

    @Test
    @DisplayName("toString exposes the sku, name, type, category and obsolete flag")
    void to_string_exposes_sku_name_type_category_and_obsolete_flag() {
        Product product = Product.create(SKU, NAME, null, WARRANTY, false, null, CATEGORY, ProductType.PACK, false,
                IntrastatCode.create("1"), VAT_TYPE);

        assertThat(product.toString())
                .isEqualTo("Product{sku=SKU-001, name=Router WiFi, type=PACK, category=Electrónica, obsolete=false}");
    }
}
