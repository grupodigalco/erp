package com.digalco.erp.shared.infrastructure.erp.wingest.tax;

import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ProductVatTypeColumnTranslator (articulo.TIPIVAART)")
class ProductVatTypeColumnTranslatorTest {

    @Nested
    @DisplayName("toColumn()")
    class ToColumn {

        @ParameterizedTest
        @CsvSource({
                "STANDARD, N",
                "REDUCED, R",
                "SUPER_REDUCED, S",
                "SPECIAL, L",
                "SUPER_REDUCED_SPECIAL, T"
        })
        @DisplayName("each constant is written as its one-char Wingest code")
        void eachConstant_isWrittenAsItsPhysicalCode(String constantName, String expectedCode) {
            ProductVatType vatType = ProductVatType.valueOf(constantName);

            assertThat(ProductVatTypeColumnTranslator.toColumn(vatType)).isEqualTo(expectedCode);
            assertThat(ProductVatTypeColumnTranslator.toColumn(vatType)).hasSize(1);
        }
    }

    @Nested
    @DisplayName("toDomain()")
    class ToDomain {

        @ParameterizedTest
        @CsvSource({
                "N, STANDARD",
                "R, REDUCED",
                "S, SUPER_REDUCED",
                "L, SPECIAL",
                "T, SUPER_REDUCED_SPECIAL"
        })
        @DisplayName("each physical code resolves to its constant")
        void eachPhysicalCode_resolvesItsConstant(String code, String expectedConstant) {
            assertThat(ProductVatTypeColumnTranslator.toDomain(code))
                    .contains(ProductVatType.valueOf(expectedConstant));
        }

        @ParameterizedTest
        @ValueSource(strings = {" n ", "r", "  s  ", "\tL", " T "})
        @DisplayName("the physical code resolves ignoring letter case and surrounding whitespace")
        void paddedLowercaseCode_isResolved(String code) {
            assertThat(ProductVatTypeColumnTranslator.toDomain(code)).isPresent();
        }

        @ParameterizedTest
        @ValueSource(strings = {"", "   ", "X", "NN", "1"})
        @DisplayName("blank or unknown code → empty (no exception)")
        void unusableCode_isNotFound(String code) {
            assertThat(ProductVatTypeColumnTranslator.toDomain(code)).isEmpty();
        }

        @Test
        @DisplayName("null code → empty (no exception)")
        void nullCode_isNotFound() {
            Optional<ProductVatType> found = ProductVatTypeColumnTranslator.toDomain(null);

            assertThat(found).isEmpty();
        }
    }

    @Nested
    @DisplayName("round trip")
    class RoundTrip {

        @Test
        @DisplayName("every constant survives the column round trip")
        void everyConstant_survivesTheRoundTrip() {
            for (ProductVatType vatType : ProductVatType.values()) {
                String code = ProductVatTypeColumnTranslator.toColumn(vatType);

                assertThat(ProductVatTypeColumnTranslator.toDomain(code)).contains(vatType);
            }
        }
    }
}
