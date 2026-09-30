package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidNameException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("TradeName value object")
class TradeNameTest {

    @Nested
    @DisplayName("validated creation (create)")
    class ValidatedCreation {

        @Test
        @DisplayName("typical value is accepted verbatim")
        void typical_accepted() {
            assertThat(TradeName.create("ACME Store").value()).isEqualTo("ACME Store");
        }

        @Test
        @DisplayName("single non-blank character is accepted")
        void singleChar_accepted() {
            assertThat(TradeName.create("X").value()).isEqualTo("X");
        }

        @Test
        @DisplayName("name with leading/trailing spaces is kept verbatim (no trim)")
        void padded_keptVerbatim() {
            assertThat(TradeName.create("  Tienda  ").value()).isEqualTo("  Tienda  ");
        }

        @Test
        @DisplayName("null throws InvalidNameException with fieldName=tradeName")
        void null_rejected() {
            assertThatThrownBy(() -> TradeName.create(null))
                    .isInstanceOf(InvalidNameException.class)
                    .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                            .isEqualTo("tradeName"));
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {" ", "   ", "\t", "\n"})
        @DisplayName("blank strings throw InvalidNameException")
        void blank_rejected(String input) {
            assertThatThrownBy(() -> TradeName.create(input))
                    .isInstanceOf(InvalidNameException.class);
        }

        @Test
        @DisplayName("Two TradeName instances with the same value are equal (record semantics)")
        void equality_byValue() {
            assertThat(TradeName.create("Tienda")).isEqualTo(TradeName.create("Tienda"));
            assertThat(TradeName.create("Tienda").hashCode()).isEqualTo(TradeName.create("Tienda").hashCode());
        }
    }

    @Nested
    @DisplayName("bypass construction (new TradeName(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new TradeName(null) succeeds and preserves null verbatim")
        void acceptsNull() {
            assertThat(new TradeName(null).value()).isNull();
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {" ", "   ", "\t", "\n"})
        void acceptsBlank(String candidate) {
            assertThat(new TradeName(candidate).value()).isEqualTo(candidate);
        }

        @Test
        @DisplayName("new TradeName preserves verbatim — no trim, no normalization")
        void preservesVerbatim() {
            assertThat(new TradeName("  Tienda  ").value()).isEqualTo("  Tienda  ");
        }
    }
}