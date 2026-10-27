package com.digalco.erp.shared.domain.valueobjects.tax;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("ProductVatType (product VAT tax type)")
class ProductVatTypeTest {

    @Nested
    @DisplayName("code()")
    class Code {

        @ParameterizedTest
        @CsvSource({
                "NORMAL, N",
                "REDUCED, R",
                "SUPER_REDUCED, S",
                "SPECIAL, L",
                "SUPER_REDUCED_SPECIAL, T"
        })
        @DisplayName("each constant exposes its single-character Wingest code")
        void eachConstant_exposesItsWingestCode(String constantName, String expectedCode) {
            ProductVatType type = ProductVatType.valueOf(constantName);

            assertThat(type.code()).isEqualTo(expectedCode);
            assertThat(type.code()).hasSize(1);
        }

        @Test
        @DisplayName("description() exposes the functional label of the type")
        void description_exposesTheFunctionalLabel() {
            assertThat(ProductVatType.NORMAL.description()).isEqualTo("Normal");
            assertThat(ProductVatType.REDUCED.description()).isEqualTo("Reducido");
            assertThat(ProductVatType.SUPER_REDUCED.description()).isEqualTo("Super-Reducido");
            assertThat(ProductVatType.SPECIAL.description()).isEqualTo("Especial");
            assertThat(ProductVatType.SUPER_REDUCED_SPECIAL.description())
                    .isEqualTo("Super-Reducido-Especial");
        }
    }

    @Nested
    @DisplayName("fromCode()")
    class FromCode {

        @ParameterizedTest
        @CsvSource({
                "N, NORMAL",
                "R, REDUCED",
                "S, SUPER_REDUCED",
                "L, SPECIAL",
                "T, SUPER_REDUCED_SPECIAL"
        })
        @DisplayName("each Wingest code resolves to its constant")
        void eachWingestCode_resolvesItsConstant(String code, String expectedConstant) {
            assertThat(ProductVatType.fromCode(code)).isEqualTo(ProductVatType.valueOf(expectedConstant));
        }

        @ParameterizedTest
        @CsvSource({
                "n, NORMAL",
                "r, REDUCED",
                "s, SUPER_REDUCED",
                "l, SPECIAL",
                "t, SUPER_REDUCED_SPECIAL"
        })
        @DisplayName("the code resolves ignoring letter case")
        void lowercaseCode_isResolvedCaseInsensitively(String code, String expectedConstant) {
            assertThat(ProductVatType.fromCode(code)).isEqualTo(ProductVatType.valueOf(expectedConstant));
        }

        @ParameterizedTest
        @ValueSource(strings = {" N ", "R", "  s  ", "\tL", " T "})
        @DisplayName("the code resolves ignoring surrounding whitespace")
        void codeSurroundedByWhitespace_isResolved(String code) {
            assertThat(ProductVatType.fromCode(code)).isNotNull();
        }

        @Test
        @DisplayName("null code → InvalidProductVatTypeException")
        void nullCode_isRejected() {
            assertThatThrownBy(() -> ProductVatType.fromCode(null))
                    .isInstanceOf(InvalidProductVatTypeException.class)
                    .hasMessageContaining("Invalid product vat type 'null'");
        }

        @ParameterizedTest
        @ValueSource(strings = {"", " ", "   ", "\t"})
        @DisplayName("empty or blank code → InvalidProductVatTypeException")
        void blankCode_isRejected(String code) {
            assertThatThrownBy(() -> ProductVatType.fromCode(code))
                    .isInstanceOf(InvalidProductVatTypeException.class);
        }

        @ParameterizedTest
        @ValueSource(strings = {"X", "NN", "1", "NR", "normal", "especial"})
        @DisplayName("unknown code → InvalidProductVatTypeException")
        void unknownCode_isRejected(String code) {
            assertThatThrownBy(() -> ProductVatType.fromCode(code))
                    .isInstanceOf(InvalidProductVatTypeException.class);
        }

        @Test
        @DisplayName("the exception exposes the rejected code")
        void exception_exposesTheRejectedCode() {
            assertThatThrownBy(() -> ProductVatType.fromCode("X"))
                    .isInstanceOf(InvalidProductVatTypeException.class)
                    .extracting(ex -> ((InvalidProductVatTypeException) ex).value())
                    .isEqualTo("X");
        }
    }

    @Nested
    @DisplayName("findByCode()")
    class FindByCode {

        @Test
        @DisplayName("valid code → present")
        void validCode_isFound() {
            assertThat(ProductVatType.findByCode("R")).contains(ProductVatType.REDUCED);
        }

        @Test
        @DisplayName("valid code with spaces and lowercase → present")
        void paddedLowercaseCode_isFound() {
            assertThat(ProductVatType.findByCode(" s ")).contains(ProductVatType.SUPER_REDUCED);
        }

        @ParameterizedTest
        @ValueSource(strings = {"", "   ", "X", "NN"})
        @DisplayName("empty or unknown code → empty (no exception)")
        void unusableCode_isNotFound(String code) {
            assertThat(ProductVatType.findByCode(code)).isEmpty();
        }

        @Test
        @DisplayName("null code → empty (no exception)")
        void nullCode_isNotFound() {
            Optional<ProductVatType> found = ProductVatType.findByCode(null);

            assertThat(found).isEmpty();
        }
    }
}
