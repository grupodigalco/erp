package com.digalco.erp.shared.domain.valueobjects.tax;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("ProductVatType (product VAT tax type)")
class ProductVatTypeTest {

    @Test
    @DisplayName("declares exactly five values in the catalogue order")
    void declares_exactly_five_values_in_the_catalogue_order() {
        assertThat(ProductVatType.values()).containsExactly(
                ProductVatType.STANDARD,
                ProductVatType.REDUCED,
                ProductVatType.SUPER_REDUCED,
                ProductVatType.SPECIAL,
                ProductVatType.SUPER_REDUCED_SPECIAL);
    }

    @Test
    @DisplayName("every constant travels as its own English name")
    void every_constant_travels_as_its_own_english_name() {
        assertThat(Arrays.stream(ProductVatType.values()).map(Enum::name))
                .containsExactly(
                        "STANDARD",
                        "REDUCED",
                        "SUPER_REDUCED",
                        "SPECIAL",
                        "SUPER_REDUCED_SPECIAL");
    }

    @Nested
    @DisplayName("parse()")
    class Parse {

        @ParameterizedTest
        @CsvSource({
                "STANDARD, STANDARD",
                "REDUCED, REDUCED",
                "SUPER_REDUCED, SUPER_REDUCED",
                "SPECIAL, SPECIAL",
                "SUPER_REDUCED_SPECIAL, SUPER_REDUCED_SPECIAL"
        })
        @DisplayName("each English token resolves to its constant")
        void eachToken_resolvesItsConstant(String token, String expectedConstant) {
            assertThat(ProductVatType.parse(token)).isEqualTo(ProductVatType.valueOf(expectedConstant));
        }

        @ParameterizedTest
        @CsvSource({
                "reduced, REDUCED",
                "REDUCED, REDUCED",
                " Super_Reduced , SUPER_REDUCED",
                "special, SPECIAL",
                "super_reduced_special, SUPER_REDUCED_SPECIAL"
        })
        @DisplayName("the token resolves ignoring letter case and surrounding whitespace")
        void token_isResolvedCaseInsensitivelyAndTrimmed(String token, String expectedConstant) {
            assertThat(ProductVatType.parse(token)).isEqualTo(ProductVatType.valueOf(expectedConstant));
        }

        @Test
        @DisplayName("null token → InvalidProductVatTypeException")
        void nullToken_isRejected() {
            assertThatThrownBy(() -> ProductVatType.parse(null))
                    .isInstanceOf(InvalidProductVatTypeException.class)
                    .hasMessageContaining("Invalid product vat type 'null'");
        }

        @ParameterizedTest
        @ValueSource(strings = {"", " ", "   ", "\t"})
        @DisplayName("empty or blank token → InvalidProductVatTypeException")
        void blankToken_isRejected(String token) {
            assertThatThrownBy(() -> ProductVatType.parse(token))
                    .isInstanceOf(InvalidProductVatTypeException.class);
        }

        @ParameterizedTest
        @ValueSource(strings = {"X", "NN", "1", "NR", "normal", "especial"})
        @DisplayName("unknown token → InvalidProductVatTypeException")
        void unknownToken_isRejected(String token) {
            assertThatThrownBy(() -> ProductVatType.parse(token))
                    .isInstanceOf(InvalidProductVatTypeException.class);
        }

        @ParameterizedTest
        @ValueSource(strings = {"N", "R", "S", "L", "T"})
        @DisplayName("the legacy physical Wingest code → InvalidProductVatTypeException")
        void legacyPhysicalCode_isRejected(String code) {
            assertThatThrownBy(() -> ProductVatType.parse(code))
                    .isInstanceOf(InvalidProductVatTypeException.class);
        }

        @Test
        @DisplayName("the exception exposes the rejected token")
        void exception_exposesTheRejectedToken() {
            assertThatThrownBy(() -> ProductVatType.parse("X"))
                    .isInstanceOf(InvalidProductVatTypeException.class)
                    .extracting(ex -> ((InvalidProductVatTypeException) ex).value())
                    .isEqualTo("X");
        }
    }

    @Nested
    @DisplayName("findByValue()")
    class FindByValue {

        @Test
        @DisplayName("valid token → present")
        void validToken_isFound() {
            assertThat(ProductVatType.findByValue("REDUCED")).contains(ProductVatType.REDUCED);
        }

        @Test
        @DisplayName("valid token with spaces and lowercase → present")
        void paddedLowercaseToken_isFound() {
            assertThat(ProductVatType.findByValue(" super_reduced ")).contains(ProductVatType.SUPER_REDUCED);
        }

        @ParameterizedTest
        @ValueSource(strings = {"", "   ", "X", "NN"})
        @DisplayName("empty or unknown token → empty (no exception)")
        void unusableToken_isNotFound(String token) {
            assertThat(ProductVatType.findByValue(token)).isEmpty();
        }

        @ParameterizedTest
        @ValueSource(strings = {"N", "R", "S", "L", "T"})
        @DisplayName("the legacy physical Wingest code → empty (no exception)")
        void legacyPhysicalCode_isNotFound(String code) {
            assertThat(ProductVatType.findByValue(code)).isEmpty();
        }

        @Test
        @DisplayName("null token → empty (no exception)")
        void nullToken_isNotFound() {
            assertThat(ProductVatType.findByValue(null)).isEmpty();
        }
    }
}
