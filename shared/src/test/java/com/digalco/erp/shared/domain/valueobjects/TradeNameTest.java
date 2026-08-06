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
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("typical value is accepted verbatim")
        void typical_accepted() {
            TradeName name = new TradeName("ACME Store");
            assertThat(name.value()).isEqualTo("ACME Store");
        }

        @Test
        @DisplayName("single non-blank character is accepted")
        void singleChar_accepted() {
            TradeName name = new TradeName("X");
            assertThat(name.value()).isEqualTo("X");
        }

        @Test
        @DisplayName("name with leading/trailing spaces is kept verbatim (no trim)")
        void padded_keptVerbatim() {
            TradeName name = new TradeName("  Tienda  ");
            assertThat(name.value()).isEqualTo("  Tienda  ");
        }
    }

    @Nested
    @DisplayName("invariant violations")
    class InvariantViolations {

        @Test
        @DisplayName("null throws InvalidNameException with fieldName=tradeName")
        void null_rejected() {
            assertThatThrownBy(() -> new TradeName(null))
                    .isInstanceOf(InvalidNameException.class)
                    .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                            .isEqualTo("tradeName"));
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {" ", "   ", "\t", "\n"})
        @DisplayName("blank strings throw InvalidNameException")
        void blank_rejected(String input) {
            assertThatThrownBy(() -> new TradeName(input))
                    .isInstanceOf(InvalidNameException.class);
        }
    }

    @Test
    @DisplayName("Two TradeName instances with the same value are equal (record semantics)")
    void equality_byValue() {
        assertThat(new TradeName("Tienda")).isEqualTo(new TradeName("Tienda"));
        assertThat(new TradeName("Tienda").hashCode()).isEqualTo(new TradeName("Tienda").hashCode());
    }
}
