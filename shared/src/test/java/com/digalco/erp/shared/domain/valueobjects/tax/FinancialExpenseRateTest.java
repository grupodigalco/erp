package com.digalco.erp.shared.domain.valueobjects.tax;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("FinancialExpenseRate value object")
class FinancialExpenseRateTest {

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("boundaries 0.00 and 100.00 are accepted (inclusive)")
        void boundaries_accepted() {
            assertThat(FinancialExpenseRate.of(new BigDecimal("0.00")).value())
                    .isEqualByComparingTo("0.00");
            assertThat(FinancialExpenseRate.of(new BigDecimal("100.00")).value())
                    .isEqualByComparingTo("100.00");
        }

        @Test
        @DisplayName("typical value 15.00 preserved as 15.00 (scale 2)")
        void typicalValue_preserved() {
            assertThat(FinancialExpenseRate.of(new BigDecimal("15.00")).value())
                    .isEqualByComparingTo("15.00");
        }

        @Test
        @DisplayName("1-decimal input is normalised to scale 2 (15.5 → 15.50)")
        void oneDecimal_normalisedToScale2() {
            assertThat(FinancialExpenseRate.of(new BigDecimal("15.5")).value())
                    .isEqualByComparingTo("15.50");
        }

        @Test
        @DisplayName("scale-0 input 0 is normalised to 0.00")
        void zeroInput_normalisedToScale2() {
            assertThat(FinancialExpenseRate.of(BigDecimal.ZERO).value())
                    .isEqualByComparingTo("0.00");
        }

        @Test
        @DisplayName("null is accepted (field is optional)")
        void null_accepted() {
            assertThat(FinancialExpenseRate.of(null)).isNull();
        }
    }

    @Nested
    @DisplayName("invariant violation")
    class InvalidConstruction {

        @ParameterizedTest(name = "negative value → rejected ({0})")
        @ValueSource(strings = {"-0.01", "-1.00", "-100.00"})
        @DisplayName("value < 0 → InvalidFinancialExpenseRateException")
        void negative_rejected(String candidate) {
            assertThatThrownBy(() -> FinancialExpenseRate.of(new BigDecimal(candidate)))
                    .isInstanceOf(InvalidFinancialExpenseRateException.class)
                    .satisfies(ex -> assertThat(((InvalidFinancialExpenseRateException) ex).reason())
                            .isEqualTo("negative"));
        }

        @ParameterizedTest(name = "value > 100 → rejected ({0})")
        @ValueSource(strings = {"100.01", "150.00", "1000.00"})
        @DisplayName("value > 100 → InvalidFinancialExpenseRateException")
        void aboveHundred_rejected(String candidate) {
            assertThatThrownBy(() -> FinancialExpenseRate.of(new BigDecimal(candidate)))
                    .isInstanceOf(InvalidFinancialExpenseRateException.class)
                    .satisfies(ex -> assertThat(((InvalidFinancialExpenseRateException) ex).reason())
                            .isEqualTo("above 100"));
        }

        @ParameterizedTest(name = "more than 2 decimals → rejected ({0})")
        @ValueSource(strings = {"15.001", "15.555", "0.0001"})
        @DisplayName("scale > 2 → InvalidFinancialExpenseRateException")
        void tooManyDecimals_rejected(String candidate) {
            assertThatThrownBy(() -> FinancialExpenseRate.of(new BigDecimal(candidate)))
                    .isInstanceOf(InvalidFinancialExpenseRateException.class)
                    .satisfies(ex -> assertThat(((InvalidFinancialExpenseRateException) ex).reason())
                            .isEqualTo("more than 2 decimals"));
        }
    }

    @Nested
    @DisplayName("equality (record semantics)")
    class Equality {

        @Test
        @DisplayName("two FinancialExpenseRate with the same value are equal")
        void equality_byValue() {
            FinancialExpenseRate a = FinancialExpenseRate.of(new BigDecimal("15.00"));
            FinancialExpenseRate b = FinancialExpenseRate.of(new BigDecimal("15.00"));
            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }

        @Test
        @DisplayName("two FinancialExpenseRate with different values are not equal")
        void inequality_byValue() {
            assertThat(FinancialExpenseRate.of(new BigDecimal("15.00")))
                    .isNotEqualTo(FinancialExpenseRate.of(new BigDecimal("21.00")));
        }
    }

    @Nested
    @DisplayName("bypass construction (new FinancialExpenseRate(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new FinancialExpenseRate(null) succeeds and wraps null in a non-null instance")
        void acceptsNull() {
            FinancialExpenseRate w = new FinancialExpenseRate(null);
            assertThat(w).isNotNull();
            assertThat(w.value()).isNull();
        }

        @Test
        @DisplayName("new FinancialExpenseRate(negative) succeeds — bypass preserves negative verbatim")
        void acceptsNegative() {
            FinancialExpenseRate w = new FinancialExpenseRate(new BigDecimal("-5.00"));
            assertThat(w.value()).isEqualByComparingTo(new BigDecimal("-5.00"));
        }

        @Test
        @DisplayName("new FinancialExpenseRate(above 100) succeeds — bypass preserves > 100 verbatim")
        void acceptsAboveHundred() {
            FinancialExpenseRate w = new FinancialExpenseRate(new BigDecimal("150.00"));
            assertThat(w.value()).isEqualByComparingTo(new BigDecimal("150.00"));
        }

        @Test
        @DisplayName("new FinancialExpenseRate(scale > 2) succeeds — bypass does NOT normalise scale")
        void doesNotNormaliseScale() {
            FinancialExpenseRate w = new FinancialExpenseRate(new BigDecimal("15.5"));
            assertThat(w.value().scale()).isEqualTo(1);
            assertThat(w.value()).isEqualByComparingTo(new BigDecimal("15.5"));
        }
    }
}