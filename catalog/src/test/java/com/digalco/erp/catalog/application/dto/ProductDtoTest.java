package com.digalco.erp.catalog.application.dto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ProductDto — contrato de validación de presencia (Bean Validation)")
class ProductDtoTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void initValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        if (factory != null) {
            factory.close();
        }
    }

    private static ProductDto dtoWithRequiredFields(String sku, String name, String category, String type) {
        return dtoWithRequiredFields(sku, name, category, type, "N");
    }

    private static ProductDto dtoWithRequiredFields(String sku, String name, String category, String type,
                                                    String vatType) {
        return new ProductDto(
                sku,
                name,
                "Taladro percutor de 800 W con percusión",
                24,
                false,
                "notas",
                category,
                type,
                true,
                "1",
                vatType);
    }

    private static Set<String> violatedPaths(ProductDto dto) {
        return validator.validate(dto).stream()
                .map(ConstraintViolation::getPropertyPath)
                .map(Object::toString)
                .collect(Collectors.toSet());
    }

    @Nested
    @DisplayName("campos obligatorios — sku")
    class Sku {

        @Test
        @DisplayName("sku ausente (null) → violación en la propiedad sku")
        void nullSku_isRejected() {
            assertThat(violatedPaths(dtoWithRequiredFields(null, "Taladro percutor 800W", "HERRAMIENTAS", "CATALOGO")))
                    .contains("sku");
        }

        @Test
        @DisplayName("sku vacío → violación en la propiedad sku")
        void blankSku_isRejected() {
            assertThat(violatedPaths(dtoWithRequiredFields("", "Taladro percutor 800W", "HERRAMIENTAS", "CATALOGO")))
                    .contains("sku");
        }

        @Test
        @DisplayName("sku con sólo espacios → violación en la propiedad sku")
        void whitespaceOnlySku_isRejected() {
            assertThat(violatedPaths(dtoWithRequiredFields("   ", "Taladro percutor 800W", "HERRAMIENTAS", "CATALOGO")))
                    .contains("sku");
        }

        @Test
        @DisplayName("sku con valor válido → ninguna violación en la propiedad sku")
        void validSku_hasNoViolation() {
            assertThat(violatedPaths(dtoWithRequiredFields("PROD-0001", "Taladro percutor 800W", "HERRAMIENTAS", "CATALOGO")))
                    .doesNotContain("sku");
        }
    }

    @Nested
    @DisplayName("campos obligatorios — name")
    class Name {

        @Test
        @DisplayName("name ausente (null) → violación en la propiedad name")
        void nullName_isRejected() {
            assertThat(violatedPaths(dtoWithRequiredFields("PROD-0001", null, "HERRAMIENTAS", "CATALOGO")))
                    .contains("name");
        }

        @Test
        @DisplayName("name vacío → violación en la propiedad name")
        void blankName_isRejected() {
            assertThat(violatedPaths(dtoWithRequiredFields("PROD-0001", "", "HERRAMIENTAS", "CATALOGO")))
                    .contains("name");
        }

        @Test
        @DisplayName("name con sólo espacios → violación en la propiedad name")
        void whitespaceOnlyName_isRejected() {
            assertThat(violatedPaths(dtoWithRequiredFields("PROD-0001", "   ", "HERRAMIENTAS", "CATALOGO")))
                    .contains("name");
        }

        @Test
        @DisplayName("name con valor válido → ninguna violación en la propiedad name")
        void validName_hasNoViolation() {
            assertThat(violatedPaths(dtoWithRequiredFields("PROD-0001", "Taladro percutor 800W", "HERRAMIENTAS", "CATALOGO")))
                    .doesNotContain("name");
        }
    }

    @Nested
    @DisplayName("campos obligatorios — category")
    class Category {

        @Test
        @DisplayName("category ausente (null) → violación en la propiedad category")
        void nullCategory_isRejected() {
            assertThat(violatedPaths(dtoWithRequiredFields("PROD-0001", "Taladro percutor 800W", null, "CATALOGO")))
                    .contains("category");
        }

        @Test
        @DisplayName("category vacío → violación en la propiedad category")
        void blankCategory_isRejected() {
            assertThat(violatedPaths(dtoWithRequiredFields("PROD-0001", "Taladro percutor 800W", "", "CATALOGO")))
                    .contains("category");
        }

        @Test
        @DisplayName("category con sólo espacios → violación en la propiedad category")
        void whitespaceOnlyCategory_isRejected() {
            assertThat(violatedPaths(dtoWithRequiredFields("PROD-0001", "Taladro percutor 800W", "   ", "CATALOGO")))
                    .contains("category");
        }

        @Test
        @DisplayName("category con valor válido → ninguna violación en la propiedad category")
        void validCategory_hasNoViolation() {
            assertThat(violatedPaths(dtoWithRequiredFields("PROD-0001", "Taladro percutor 800W", "HERRAMIENTAS", "CATALOGO")))
                    .doesNotContain("category");
        }
    }

    @Nested
    @DisplayName("campos obligatorios — type")
    class Type {

        @Test
        @DisplayName("type ausente (null) → violación en la propiedad type")
        void nullType_isRejected() {
            assertThat(violatedPaths(dtoWithRequiredFields("PROD-0001", "Taladro percutor 800W", "HERRAMIENTAS", null)))
                    .contains("type");
        }

        @Test
        @DisplayName("type vacío → violación en la propiedad type")
        void blankType_isRejected() {
            assertThat(violatedPaths(dtoWithRequiredFields("PROD-0001", "Taladro percutor 800W", "HERRAMIENTAS", "")))
                    .contains("type");
        }

        @Test
        @DisplayName("type con sólo espacios → violación en la propiedad type")
        void whitespaceOnlyType_isRejected() {
            assertThat(violatedPaths(dtoWithRequiredFields("PROD-0001", "Taladro percutor 800W", "HERRAMIENTAS", "   ")))
                    .contains("type");
        }

        @Test
        @DisplayName("type con valor válido → ninguna violación en la propiedad type")
        void validType_hasNoViolation() {
            assertThat(violatedPaths(dtoWithRequiredFields("PROD-0001", "Taladro percutor 800W", "HERRAMIENTAS", "CATALOGO")))
                    .doesNotContain("type");
        }
    }

    @Nested
    @DisplayName("campos obligatorios — vatType")
    class VatType {

        @Test
        @DisplayName("vatType ausente (null) → violación en la propiedad vatType")
        void nullVatType_isRejected() {
            assertThat(violatedPaths(dtoWithRequiredFields("PROD-0001", "Taladro percutor 800W", "HERRAMIENTAS",
                    "CATALOGO", null)))
                    .contains("vatType");
        }

        @Test
        @DisplayName("vatType vacío → violación en la propiedad vatType")
        void blankVatType_isRejected() {
            assertThat(violatedPaths(dtoWithRequiredFields("PROD-0001", "Taladro percutor 800W", "HERRAMIENTAS",
                    "CATALOGO", "")))
                    .contains("vatType");
        }

        @Test
        @DisplayName("vatType con sólo espacios → violación en la propiedad vatType")
        void whitespaceOnlyVatType_isRejected() {
            assertThat(violatedPaths(dtoWithRequiredFields("PROD-0001", "Taladro percutor 800W", "HERRAMIENTAS",
                    "CATALOGO", "   ")))
                    .contains("vatType");
        }

        @Test
        @DisplayName("vatType con valor válido → ninguna violación en la propiedad vatType")
        void validVatType_hasNoViolation() {
            assertThat(violatedPaths(dtoWithRequiredFields("PROD-0001", "Taladro percutor 800W", "HERRAMIENTAS",
                    "CATALOGO", "N")))
                    .doesNotContain("vatType");
        }

        @Test
        @DisplayName("vatType con código desconocido → sin violación en el DTO (la invariante vive en el value object)")
        void unknownVatType_producesNoDtoViolation() {
            assertThat(violatedPaths(dtoWithRequiredFields("PROD-0001", "Taladro percutor 800W", "HERRAMIENTAS",
                    "CATALOGO", "X")))
                    .isEmpty();
        }
    }

    @Nested
    @DisplayName("campos opcionales — sin constraint en el DTO")
    class OptionalFields {

        @Test
        @DisplayName("warrantyDays, intrastatCode, description y notes ausentes → ninguna violación")
        void absentOptionalFields_produceNoViolation() {
            ProductDto dto = new ProductDto(
                    "PROD-0001",
                    "Taladro percutor 800W",
                    null,
                    null,
                    false,
                    null,
                    "HERRAMIENTAS",
                    "CATALOGO",
                    false,
                    null,
                    "N");

            assertThat(violatedPaths(dto)).isEmpty();
        }

        @Test
        @DisplayName("warrantyDays fuera de rango → sin violación en el DTO (la invariante vive en el value object)")
        void outOfRangeWarrantyDays_producesNoDtoViolation() {
            ProductDto dto = new ProductDto(
                    "PROD-0001",
                    "Taladro percutor 800W",
                    null,
                    5000,
                    false,
                    null,
                    "HERRAMIENTAS",
                    "CATALOGO",
                    false,
                    null,
                    "N");

            assertThat(violatedPaths(dto)).isEmpty();
        }

        @Test
        @DisplayName("intrastatCode con formato inválido → sin violación en el DTO (la invariante vive en el value object)")
        void invalidIntrastatCode_producesNoDtoViolation() {
            ProductDto dto = new ProductDto(
                    "PROD-0001",
                    "Taladro percutor 800W",
                    null,
                    null,
                    false,
                    null,
                    "HERRAMIENTAS",
                    "CATALOGO",
                    false,
                    "ABC",
                    "N");

            assertThat(violatedPaths(dto)).isEmpty();
        }

        @Test
        @DisplayName("type fuera del catálogo del enum → sin violación en el DTO (la invariante vive en el value object)")
        void unknownType_producesNoDtoViolation() {
            ProductDto dto = dtoWithRequiredFields("PROD-0001", "Taladro percutor 800W", "HERRAMIENTAS", "INVALIDO");

            assertThat(violatedPaths(dto)).isEmpty();
        }

        @Test
        @DisplayName("sku por encima del máximo del ERP Externo → sin violación en el DTO (la invariante vive en el value object)")
        void tooLongSku_producesNoDtoViolation() {
            ProductDto dto = dtoWithRequiredFields("P".repeat(21), "Taladro percutor 800W", "HERRAMIENTAS", "CATALOGO");

            assertThat(violatedPaths(dto)).isEmpty();
        }
    }
}
