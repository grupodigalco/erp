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

@DisplayName("ProductVatType (tipo impositivo de IVA de producto)")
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
        @DisplayName("cada constante expone el código de un carácter de Wingest")
        void eachConstant_exposesItsWingestCode(String constantName, String expectedCode) {
            ProductVatType type = ProductVatType.valueOf(constantName);

            assertThat(type.code()).isEqualTo(expectedCode);
            assertThat(type.code()).hasSize(1);
        }

        @Test
        @DisplayName("description() expone la etiqueta funcional del tipo")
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
        @DisplayName("cada código de Wingest resuelve su constante")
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
        @DisplayName("el código se resuelve ignorando mayúsculas y minúsculas")
        void lowercaseCode_isResolvedCaseInsensitively(String code, String expectedConstant) {
            assertThat(ProductVatType.fromCode(code)).isEqualTo(ProductVatType.valueOf(expectedConstant));
        }

        @ParameterizedTest
        @ValueSource(strings = {" N ", "R", "  s  ", "\tL", " T "})
        @DisplayName("el código se resuelve ignorando espacios en blanco")
        void codeSurroundedByWhitespace_isResolved(String code) {
            assertThat(ProductVatType.fromCode(code)).isNotNull();
        }

        @Test
        @DisplayName("código nulo → InvalidProductVatTypeException")
        void nullCode_isRejected() {
            assertThatThrownBy(() -> ProductVatType.fromCode(null))
                    .isInstanceOf(InvalidProductVatTypeException.class)
                    .hasMessageContaining("Invalid product vat type 'null'");
        }

        @ParameterizedTest
        @ValueSource(strings = {"", " ", "   ", "\t"})
        @DisplayName("código vacío o en blanco → InvalidProductVatTypeException")
        void blankCode_isRejected(String code) {
            assertThatThrownBy(() -> ProductVatType.fromCode(code))
                    .isInstanceOf(InvalidProductVatTypeException.class);
        }

        @ParameterizedTest
        @ValueSource(strings = {"X", "NN", "1", "NR", "normal", "especial"})
        @DisplayName("código desconocido → InvalidProductVatTypeException")
        void unknownCode_isRejected(String code) {
            assertThatThrownBy(() -> ProductVatType.fromCode(code))
                    .isInstanceOf(InvalidProductVatTypeException.class);
        }

        @Test
        @DisplayName("la excepción expone el código rechazado")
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
        @DisplayName("código válido → presente")
        void validCode_isFound() {
            assertThat(ProductVatType.findByCode("R")).contains(ProductVatType.REDUCED);
        }

        @Test
        @DisplayName("código válido con espacios y minúsculas → presente")
        void paddedLowercaseCode_isFound() {
            assertThat(ProductVatType.findByCode(" s ")).contains(ProductVatType.SUPER_REDUCED);
        }

        @ParameterizedTest
        @ValueSource(strings = {"", "   ", "X", "NN"})
        @DisplayName("código vacío o desconocido → vacío (sin excepción)")
        void unusableCode_isNotFound(String code) {
            assertThat(ProductVatType.findByCode(code)).isEmpty();
        }

        @Test
        @DisplayName("código nulo → vacío (sin excepción)")
        void nullCode_isNotFound() {
            Optional<ProductVatType> found = ProductVatType.findByCode(null);

            assertThat(found).isEmpty();
        }
    }
}
