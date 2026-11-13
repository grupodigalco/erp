package com.digalco.erp.catalog.application.mapper;

import com.digalco.erp.catalog.application.dto.ProductDto;
import com.digalco.erp.catalog.domain.entities.Product;
import com.digalco.erp.catalog.domain.valueobjects.ProductType;
import com.digalco.erp.shared.domain.valueobjects.fiscal.InvalidIntrastatCodeException;
import com.digalco.erp.shared.domain.valueobjects.fiscal.IntrastatCode;
import com.digalco.erp.shared.domain.valueobjects.tax.InvalidProductVatTypeException;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("ProductApplicationMapper (DTO <-> Product)")
class ProductApplicationMapperTest {

    private static ProductDto dtoOf(String sku,
                                    String name,
                                    String description,
                                    Integer warrantyDays,
                                    boolean obsolete,
                                    String notes,
                                    String category,
                                    String type,
                                    boolean serialTracked,
                                    String intrastatCode,
                                    String vatType) {
        return new ProductDto(sku, name, description, warrantyDays, obsolete, notes,
                category, type, serialTracked, intrastatCode, vatType);
    }

    private static ProductDto validDto() {
        return dtoOf("PROD-0001", "Taladro percutor 800W", "Taladro profesional",
                24, false, "Stock en almacén", "HERRAMIENTAS", "CATALOG", true, "1", "STANDARD");
    }

    @Nested
    @DisplayName("toDomain")
    class ToDomain {

        @Test
        @DisplayName("valid DTO → Product with the eleven contract values")
        void validDto_mapsEveryValue() {
            Product product = ProductApplicationMapper.toDomain(validDto());

            assertThat(product.sku().value()).isEqualTo("PROD-0001");
            assertThat(product.name().value()).isEqualTo("Taladro percutor 800W");
            assertThat(product.description()).isEqualTo("Taladro profesional");
            assertThat(product.warrantyDays().value()).isEqualTo(24);
            assertThat(product.obsolete()).isFalse();
            assertThat(product.notes()).isEqualTo("Stock en almacén");
            assertThat(product.category().value()).isEqualTo("HERRAMIENTAS");
            assertThat(product.type()).isEqualTo(ProductType.CATALOG);
            assertThat(product.serialTracked()).isTrue();
            assertThat(product.intrastatCode().value()).isEqualTo("1");
            assertThat(product.vatType()).isEqualTo(ProductVatType.STANDARD);
        }

        @Test
        @DisplayName("absent warrantyDays → domain sentinel -1 (no warranty)")
        void nullWarrantyDays_mapsToNoWarrantySentinel() {
            ProductDto dto = dtoOf("PROD-0002", "Cinta métrica", null, null,
                    false, null, "HERRAMIENTAS", "CATALOG", false, "1", "STANDARD");

            Product product = ProductApplicationMapper.toDomain(dto);

            assertThat(product.warrantyDays().value()).isEqualTo(-1);
            assertThat(product.warrantyDays().isWithoutWarranty()).isTrue();
        }

        @Test
        @DisplayName("lower case type resolves to the domain enum")
        void lowercaseType_isParsedCaseInsensitively() {
            ProductDto dto = dtoOf("PROD-0003", "Kit de tornillos", null, 12,
                    false, null, "HERRAMIENTAS", "kit", false, "1", "STANDARD");

            Product product = ProductApplicationMapper.toDomain(dto);

            assertThat(product.type()).isEqualTo(ProductType.KIT);
        }

        @Test
        @DisplayName("absent intrastatCode → default value '1' (no customs)")
        void nullIntrastatCode_mapsToDefault() {
            ProductDto dto = dtoOf("PROD-0004", "Bolsa de tornillos", null, 0,
                    false, null, "HERRAMIENTAS", "PACK", false, null, "STANDARD");

            Product product = ProductApplicationMapper.toDomain(dto);

            assertThat(product.intrastatCode().value()).isEqualTo("1");
        }

        @Test
        @DisplayName("blank intrastatCode → default value '1' (no customs)")
        void blankIntrastatCode_mapsToDefault() {
            ProductDto dto = dtoOf("PROD-0009", "Bolsa de tornillos", null, 0,
                    false, null, "HERRAMIENTAS", "PACK", false, "   ", "STANDARD");

            Product product = ProductApplicationMapper.toDomain(dto);

            assertThat(product.intrastatCode().value()).isEqualTo("1");
        }

        @Test
        @DisplayName("absent intrastatCode → the default heading is built through the validated factory")
        void absentIntrastatCode_isBuiltThroughTheValidatedFactory() {
            ProductDto dto = dtoOf("PROD-0011", "Bolsa de tornillos", null, 0,
                    false, null, "HERRAMIENTAS", "PACK", false, null, "STANDARD");

            Product product = ProductApplicationMapper.toDomain(dto);

            assertThat(product.intrastatCode()).isEqualTo(IntrastatCode.create(IntrastatCode.NO_CUSTOMS));
        }

        @Test
        @DisplayName("invalid intrastatCode → the domain value object rejects it")
        void invalidIntrastatCode_isRejectedByTheDomain() {
            ProductDto dto = dtoOf("PROD-0010", "Producto inválido", null, 0,
                    false, null, "HERRAMIENTAS", "CATALOG", false, "ABC", "STANDARD");

            assertThatThrownBy(() -> ProductApplicationMapper.toDomain(dto))
                    .isInstanceOf(InvalidIntrastatCodeException.class);
        }

        @Test
        @DisplayName("lower case vatType resolves to the domain enum")
        void lowercaseVatType_isParsedCaseInsensitively() {
            ProductDto dto = dtoOf("PROD-0006", "Cable USB-C", null, 0,
                    false, null, "HERRAMIENTAS", "CATALOG", false, "1", "reduced");

            Product product = ProductApplicationMapper.toDomain(dto);

            assertThat(product.vatType()).isEqualTo(ProductVatType.REDUCED);
        }

        @Test
        @DisplayName("unknown VAT type → the domain value object rejects it")
        void unknownVatType_isRejectedByDomain() {
            ProductDto dto = dtoOf("PROD-0007", "Producto inválido", null, 0,
                    false, null, "HERRAMIENTAS", "CATALOG", false, "1", "X");

            assertThatThrownBy(() -> ProductApplicationMapper.toDomain(dto))
                    .isInstanceOf(InvalidProductVatTypeException.class);
        }

        @Test
        @DisplayName("absent vatType → the domain value object rejects it")
        void absentVatType_isRejectedByDomain() {
            ProductDto dto = dtoOf("PROD-0008", "Producto sin tipo de IVA", null, 0,
                    false, null, "HERRAMIENTAS", "CATALOG", false, "1", null);

            assertThatThrownBy(() -> ProductApplicationMapper.toDomain(dto))
                    .isInstanceOf(InvalidProductVatTypeException.class);
        }

        @Test
        @DisplayName("unknown type → the domain value object rejects it")
        void unknownType_isRejectedByDomain() {
            ProductDto dto = dtoOf("PROD-0005", "Producto inválido", null, 0,
                    false, null, "HERRAMIENTAS", "NO_EXISTE", false, "1", "STANDARD");

            assertThatThrownBy(() -> ProductApplicationMapper.toDomain(dto))
                    .isInstanceOf(RuntimeException.class);
        }
    }

    @Nested
    @DisplayName("toDto")
    class ToDto {

        @Test
        @DisplayName("Product → DTO rehydrates the eleven contract values")
        void product_mapsBackToDto() {
            Product product = ProductApplicationMapper.toDomain(validDto());

            ProductDto dto = ProductApplicationMapper.toDto(product);

            assertThat(dto.sku()).isEqualTo("PROD-0001");
            assertThat(dto.name()).isEqualTo("Taladro percutor 800W");
            assertThat(dto.description()).isEqualTo("Taladro profesional");
            assertThat(dto.warrantyDays()).isEqualTo(24);
            assertThat(dto.obsolete()).isFalse();
            assertThat(dto.notes()).isEqualTo("Stock en almacén");
            assertThat(dto.category()).isEqualTo("HERRAMIENTAS");
            assertThat(dto.type()).isEqualTo("CATALOG");
            assertThat(dto.serialTracked()).isTrue();
            assertThat(dto.intrastatCode()).isEqualTo("1");
            assertThat(dto.vatType()).isEqualTo("STANDARD");
        }

        @Test
        @DisplayName("DTO → domain → DTO round trip preserves the values")
        void roundTrip_preservesEveryValue() {
            ProductDto original = validDto();

            ProductDto roundTripped =
                    ProductApplicationMapper.toDto(ProductApplicationMapper.toDomain(original));

            assertThat(roundTripped).isEqualTo(original);
        }
    }
}
