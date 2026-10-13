package com.digalco.erp.shared.domain.valueobjects.payment;

import com.digalco.erp.shared.domain.valueobjects.payment.InvalidCurrencyException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Currency enum")
class CurrencyTest {

    @Test
    @DisplayName("declares exactly three values: EUR, GBP, USD")
    void declaresThreeValues() {
        assertThat(Currency.values())
                .containsExactly(
                        Currency.EUR,
                        Currency.GBP,
                        Currency.USD);
    }

    @Nested
    @DisplayName("fromCode")
    class FromCode {

        @Test
        @DisplayName("returns the matching enum for every declared ISO code (EUR, GBP, USD)")
        void returnsMatchingEnumForKnownCodes() {
            assertThat(Currency.fromCode("EUR")).isEqualTo(Currency.EUR);
            assertThat(Currency.fromCode("GBP")).isEqualTo(Currency.GBP);
            assertThat(Currency.fromCode("USD")).isEqualTo(Currency.USD);
        }

        @Test
        @DisplayName("trims surrounding whitespace and upper-cases the input")
        void trimsAndUppercasesInput() {
            assertThat(Currency.fromCode(" eur ")).isEqualTo(Currency.EUR);
            assertThat(Currency.fromCode("gbp")).isEqualTo(Currency.GBP);
            assertThat(Currency.fromCode("\tusd\n")).isEqualTo(Currency.USD);
        }

        @Test
        @DisplayName("rejects an unknown ISO code with InvalidCurrencyException")
        void rejectsUnknownCode() {
            assertThatThrownBy(() -> Currency.fromCode("JPY"))
                    .isInstanceOf(InvalidCurrencyException.class)
                    .hasMessageContaining("JPY");
        }

        @Test
        @DisplayName("rejects null input with InvalidCurrencyException")
        void rejectsNull() {
            assertThatThrownBy(() -> Currency.fromCode(null))
                    .isInstanceOf(InvalidCurrencyException.class)
                    .hasMessageContaining("null");
        }

        @Test
        @DisplayName("rejects blank input with InvalidCurrencyException")
        void rejectsBlank() {
            assertThatThrownBy(() -> Currency.fromCode(""))
                    .isInstanceOf(InvalidCurrencyException.class);
            assertThatThrownBy(() -> Currency.fromCode("   "))
                    .isInstanceOf(InvalidCurrencyException.class);
        }
    }
}