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

@DisplayName("ProductDto — presence validation contract (Bean Validation)")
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
        return dtoWithRequiredFields(sku, name, category, type, "STANDARD");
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
    @DisplayName("required fields — sku")
    class Sku {

        @Test
        @DisplayName("sku absent (null) → violation on the sku property")
        void nullSku_isRejected() {
            assertThat(violatedPaths(dtoWithRequiredFields(null, "Taladro percutor 800W", "HERRAMIENTAS", "CATALOG")))
                    .contains("sku");
        }

        @Test
        @DisplayName("blank sku → violation on the sku property")
        void blankSku_isRejected() {
            assertThat(violatedPaths(dtoWithRequiredFields("", "Taladro percutor 800W", "HERRAMIENTAS", "CATALOG")))
                    .contains("sku");
        }

        @Test
        @DisplayName("sku with only spaces → violation on the sku property")
        void whitespaceOnlySku_isRejected() {
            assertThat(violatedPaths(dtoWithRequiredFields("   ", "Taladro percutor 800W", "HERRAMIENTAS", "CATALOG")))
                    .contains("sku");
        }

        @Test
        @DisplayName("valid sku → no violation on the sku property")
        void validSku_hasNoViolation() {
            assertThat(violatedPaths(dtoWithRequiredFields("PROD-0001", "Taladro percutor 800W", "HERRAMIENTAS", "CATALOG")))
                    .doesNotContain("sku");
        }
    }

    @Nested
    @DisplayName("required fields — name")
    class Name {

        @Test
        @DisplayName("name absent (null) → violation on the name property")
        void nullName_isRejected() {
            assertThat(violatedPaths(dtoWithRequiredFields("PROD-0001", null, "HERRAMIENTAS", "CATALOG")))
                    .contains("name");
        }

        @Test
        @DisplayName("blank name → violation on the name property")
        void blankName_isRejected() {
            assertThat(violatedPaths(dtoWithRequiredFields("PROD-0001", "", "HERRAMIENTAS", "CATALOG")))
                    .contains("name");
        }

        @Test
        @DisplayName("name with only spaces → violation on the name property")
        void whitespaceOnlyName_isRejected() {
            assertThat(violatedPaths(dtoWithRequiredFields("PROD-0001", "   ", "HERRAMIENTAS", "CATALOG")))
                    .contains("name");
        }

        @Test
        @DisplayName("valid name → no violation on the name property")
        void validName_hasNoViolation() {
            assertThat(violatedPaths(dtoWithRequiredFields("PROD-0001", "Taladro percutor 800W", "HERRAMIENTAS", "CATALOG")))
                    .doesNotContain("name");
        }
    }

    @Nested
    @DisplayName("required fields — category")
    class Category {

        @Test
        @DisplayName("category absent (null) → violation on the category property")
        void nullCategory_isRejected() {
            assertThat(violatedPaths(dtoWithRequiredFields("PROD-0001", "Taladro percutor 800W", null, "CATALOG")))
                    .contains("category");
        }

        @Test
        @DisplayName("blank category → violation on the category property")
        void blankCategory_isRejected() {
            assertThat(violatedPaths(dtoWithRequiredFields("PROD-0001", "Taladro percutor 800W", "", "CATALOG")))
                    .contains("category");
        }

        @Test
        @DisplayName("category with only spaces → violation on the category property")
        void whitespaceOnlyCategory_isRejected() {
            assertThat(violatedPaths(dtoWithRequiredFields("PROD-0001", "Taladro percutor 800W", "   ", "CATALOG")))
                    .contains("category");
        }

        @Test
        @DisplayName("valid category → no violation on the category property")
        void validCategory_hasNoViolation() {
            assertThat(violatedPaths(dtoWithRequiredFields("PROD-0001", "Taladro percutor 800W", "HERRAMIENTAS", "CATALOG")))
                    .doesNotContain("category");
        }
    }

    @Nested
    @DisplayName("required fields — type")
    class Type {

        @Test
        @DisplayName("type absent (null) → violation on the type property")
        void nullType_isRejected() {
            assertThat(violatedPaths(dtoWithRequiredFields("PROD-0001", "Taladro percutor 800W", "HERRAMIENTAS", null)))
                    .contains("type");
        }

        @Test
        @DisplayName("blank type → violation on the type property")
        void blankType_isRejected() {
            assertThat(violatedPaths(dtoWithRequiredFields("PROD-0001", "Taladro percutor 800W", "HERRAMIENTAS", "")))
                    .contains("type");
        }

        @Test
        @DisplayName("type with only spaces → violation on the type property")
        void whitespaceOnlyType_isRejected() {
            assertThat(violatedPaths(dtoWithRequiredFields("PROD-0001", "Taladro percutor 800W", "HERRAMIENTAS", "   ")))
                    .contains("type");
        }

        @Test
        @DisplayName("valid type → no violation on the type property")
        void validType_hasNoViolation() {
            assertThat(violatedPaths(dtoWithRequiredFields("PROD-0001", "Taladro percutor 800W", "HERRAMIENTAS", "CATALOG")))
                    .doesNotContain("type");
        }
    }

    @Nested
    @DisplayName("required fields — vatType")
    class VatType {

        @Test
        @DisplayName("vatType absent (null) → violation on the vatType property")
        void nullVatType_isRejected() {
            assertThat(violatedPaths(dtoWithRequiredFields("PROD-0001", "Taladro percutor 800W", "HERRAMIENTAS",
                    "CATALOG", null)))
                    .contains("vatType");
        }

        @Test
        @DisplayName("blank vatType → violation on the vatType property")
        void blankVatType_isRejected() {
            assertThat(violatedPaths(dtoWithRequiredFields("PROD-0001", "Taladro percutor 800W", "HERRAMIENTAS",
                    "CATALOG", "")))
                    .contains("vatType");
        }

        @Test
        @DisplayName("vatType with only spaces → violation on the vatType property")
        void whitespaceOnlyVatType_isRejected() {
            assertThat(violatedPaths(dtoWithRequiredFields("PROD-0001", "Taladro percutor 800W", "HERRAMIENTAS",
                    "CATALOG", "   ")))
                    .contains("vatType");
        }

        @Test
        @DisplayName("valid vatType → no violation on the vatType property")
        void validVatType_hasNoViolation() {
            assertThat(violatedPaths(dtoWithRequiredFields("PROD-0001", "Taladro percutor 800W", "HERRAMIENTAS",
                    "CATALOG", "STANDARD")))
                    .doesNotContain("vatType");
        }

        @Test
        @DisplayName("vatType with an unknown code → no DTO violation (the invariant lives in the value object)")
        void unknownVatType_producesNoDtoViolation() {
            assertThat(violatedPaths(dtoWithRequiredFields("PROD-0001", "Taladro percutor 800W", "HERRAMIENTAS",
                    "CATALOG", "X")))
                    .isEmpty();
        }
    }

    @Nested
    @DisplayName("optional fields — no constraint in the DTO")
    class OptionalFields {

        @Test
        @DisplayName("absent warrantyDays, intrastatCode, description and notes → no violation")
        void absentOptionalFields_produceNoViolation() {
            ProductDto dto = new ProductDto(
                    "PROD-0001",
                    "Taladro percutor 800W",
                    null,
                    null,
                    false,
                    null,
                    "HERRAMIENTAS",
                    "CATALOG",
                    false,
                    null,
                    "STANDARD");

            assertThat(violatedPaths(dto)).isEmpty();
        }

        @Test
        @DisplayName("out of range warrantyDays → no DTO violation (the invariant lives in the value object)")
        void outOfRangeWarrantyDays_producesNoDtoViolation() {
            ProductDto dto = new ProductDto(
                    "PROD-0001",
                    "Taladro percutor 800W",
                    null,
                    5000,
                    false,
                    null,
                    "HERRAMIENTAS",
                    "CATALOG",
                    false,
                    null,
                    "STANDARD");

            assertThat(violatedPaths(dto)).isEmpty();
        }

        @Test
        @DisplayName("intrastatCode with an invalid format → no DTO violation (the invariant lives in the value object)")
        void invalidIntrastatCode_producesNoDtoViolation() {
            ProductDto dto = new ProductDto(
                    "PROD-0001",
                    "Taladro percutor 800W",
                    null,
                    null,
                    false,
                    null,
                    "HERRAMIENTAS",
                    "CATALOG",
                    false,
                    "ABC",
                    "STANDARD");

            assertThat(violatedPaths(dto)).isEmpty();
        }

        @Test
        @DisplayName("type outside the enum catalog → no DTO violation (the invariant lives in the value object)")
        void unknownType_producesNoDtoViolation() {
            ProductDto dto = dtoWithRequiredFields("PROD-0001", "Taladro percutor 800W", "HERRAMIENTAS", "INVALID");

            assertThat(violatedPaths(dto)).isEmpty();
        }

        @Test
        @DisplayName("sku above the External ERP maximum → no DTO violation (the invariant lives in the value object)")
        void tooLongSku_producesNoDtoViolation() {
            ProductDto dto = dtoWithRequiredFields("P".repeat(21), "Taladro percutor 800W", "HERRAMIENTAS", "CATALOG");

            assertThat(violatedPaths(dto)).isEmpty();
        }
    }
}
