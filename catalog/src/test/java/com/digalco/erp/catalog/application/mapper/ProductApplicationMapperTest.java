package com.digalco.erp.catalog.application.mapper;

import com.digalco.erp.catalog.application.dto.ProductDto;
import com.digalco.erp.catalog.domain.entities.Product;
import com.digalco.erp.catalog.domain.valueobjects.ProductType;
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
                24, false, "Stock en almacén", "HERRAMIENTAS", "CATALOGO", true, "1", "N");
    }

    @Nested
    @DisplayName("toDomain")
    class ToDomain {

        @Test
        @DisplayName("DTO válido → Product con los once valores del contrato")
        void validDto_mapsEveryValue() {
            Product product = ProductApplicationMapper.toDomain(validDto());

            assertThat(product.sku().value()).isEqualTo("PROD-0001");
            assertThat(product.name().value()).isEqualTo("Taladro percutor 800W");
            assertThat(product.description()).isEqualTo("Taladro profesional");
            assertThat(product.warrantyDays().value()).isEqualTo(24);
            assertThat(product.obsolete()).isFalse();
            assertThat(product.notes()).isEqualTo("Stock en almacén");
            assertThat(product.category().value()).isEqualTo("HERRAMIENTAS");
            assertThat(product.type()).isEqualTo(ProductType.CATALOGO);
            assertThat(product.serialTracked()).isTrue();
            assertThat(product.intrastatCode().value()).isEqualTo("1");
            assertThat(product.vatType()).isEqualTo(ProductVatType.NORMAL);
        }

        @Test
        @DisplayName("warrantyDays ausente → centinela de dominio -1 (sin garantía)")
        void nullWarrantyDays_mapsToNoWarrantySentinel() {
            ProductDto dto = dtoOf("PROD-0002", "Cinta métrica", null, null,
                    false, null, "HERRAMIENTAS", "CATALOGO", false, "1", "N");

            Product product = ProductApplicationMapper.toDomain(dto);

            assertThat(product.warrantyDays().value()).isEqualTo(-1);
            assertThat(product.warrantyDays().isWithoutWarranty()).isTrue();
        }

        @Test
        @DisplayName("type en minúsculas se resuelve al enum del dominio")
        void lowercaseType_isParsedCaseInsensitively() {
            ProductDto dto = dtoOf("PROD-0003", "Kit de tornillos", null, 12,
                    false, null, "HERRAMIENTAS", "kit", false, "1", "N");

            Product product = ProductApplicationMapper.toDomain(dto);

            assertThat(product.type()).isEqualTo(ProductType.KIT);
        }

        @Test
        @DisplayName("intrastatCode ausente → valor por defecto '1' (sin aduana)")
        void nullIntrastatCode_mapsToDefault() {
            ProductDto dto = dtoOf("PROD-0004", "Bolsa de tornillos", null, 0,
                    false, null, "HERRAMIENTAS", "PACK", false, null, "N");

            Product product = ProductApplicationMapper.toDomain(dto);

            assertThat(product.intrastatCode().value()).isEqualTo("1");
        }

        @Test
        @DisplayName("vatType en minúsculas se resuelve al enum del dominio")
        void lowercaseVatType_isParsedCaseInsensitively() {
            ProductDto dto = dtoOf("PROD-0006", "Cable USB-C", null, 0,
                    false, null, "HERRAMIENTAS", "CATALOGO", false, "1", "r");

            Product product = ProductApplicationMapper.toDomain(dto);

            assertThat(product.vatType()).isEqualTo(ProductVatType.REDUCED);
        }

        @Test
        @DisplayName("vatType desconocido → la invariante la rechaza el VO de dominio")
        void unknownVatType_isRejectedByDomain() {
            ProductDto dto = dtoOf("PROD-0007", "Producto inválido", null, 0,
                    false, null, "HERRAMIENTAS", "CATALOGO", false, "1", "X");

            assertThatThrownBy(() -> ProductApplicationMapper.toDomain(dto))
                    .isInstanceOf(InvalidProductVatTypeException.class);
        }

        @Test
        @DisplayName("vatType ausente → la invariante la rechaza el VO de dominio")
        void absentVatType_isRejectedByDomain() {
            ProductDto dto = dtoOf("PROD-0008", "Producto sin tipo de IVA", null, 0,
                    false, null, "HERRAMIENTAS", "CATALOGO", false, "1", null);

            assertThatThrownBy(() -> ProductApplicationMapper.toDomain(dto))
                    .isInstanceOf(InvalidProductVatTypeException.class);
        }

        @Test
        @DisplayName("type desconocido → la invariante la rechaza el VO de dominio")
        void unknownType_isRejectedByDomain() {
            ProductDto dto = dtoOf("PROD-0005", "Producto inválido", null, 0,
                    false, null, "HERRAMIENTAS", "NO_EXISTE", false, "1", "N");

            assertThatThrownBy(() -> ProductApplicationMapper.toDomain(dto))
                    .isInstanceOf(RuntimeException.class);
        }
    }

    @Nested
    @DisplayName("toDto")
    class ToDto {

        @Test
        @DisplayName("Product → DTO rehidrata los once valores del contrato")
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
            assertThat(dto.type()).isEqualTo("CATALOGO");
            assertThat(dto.serialTracked()).isTrue();
            assertThat(dto.intrastatCode()).isEqualTo("1");
            assertThat(dto.vatType()).isEqualTo("N");
        }

        @Test
        @DisplayName("ida y vuelta DTO → dominio → DTO preserva los valores")
        void roundTrip_preservesEveryValue() {
            ProductDto original = validDto();

            ProductDto roundTripped =
                    ProductApplicationMapper.toDto(ProductApplicationMapper.toDomain(original));

            assertThat(roundTripped).isEqualTo(original);
        }
    }
}
