package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidWithholdingRateException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link WithholdingRate}.
 * <p>
 * The VO enforces four invariants:
 * <ol>
 *   <li>The {@code value} is either {@code null} or satisfies
 *       {@code 0 ≤ value ≤ 100}.</li>
 *   <li>The scale of {@code value} does not exceed 2 decimals
 *       (currency precision).</li>
 *   <li>The stored value is normalised to scale 2 (HALF_UP) for
 *       consistency.</li>
 *   <li>Two {@code WithholdingRate} instances with the same value are
 *       equal (record semantics).</li>
 * </ol>
 * The nullable invariant mirrors the Javadoc on
 * {@code CustomerIdentification.withholdings}: the field is optional
 * by design (not every customer carries an IRPF retention).
 */
@DisplayName("WithholdingRate value object")
class WithholdingRateTest {

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("boundaries 0.00 and 100.00 are accepted (inclusive)")
        void boundaries_accepted() {
            assertThat(WithholdingRate.of(new BigDecimal("0.00")).value())
                    .isEqualByComparingTo("0.00");
            assertThat(WithholdingRate.of(new BigDecimal("100.00")).value())
                    .isEqualByComparingTo("100.00");
        }

        @Test
        @DisplayName("typical value 15.00 preserved as 15.00 (scale 2)")
        void typicalValue_preserved() {
            assertThat(WithholdingRate.of(new BigDecimal("15.00")).value())
                    .isEqualByComparingTo("15.00");
        }

        @Test
        @DisplayName("1-decimal input is normalised to scale 2 (15.5 → 15.50)")
        void oneDecimal_normalisedToScale2() {
            assertThat(WithholdingRate.of(new BigDecimal("15.5")).value())
                    .isEqualByComparingTo("15.50");
        }

        @Test
        @DisplayName("scale-0 input 0 is normalised to 0.00")
        void zeroInput_normalisedToScale2() {
            assertThat(WithholdingRate.of(BigDecimal.ZERO).value())
                    .isEqualByComparingTo("0.00");
        }

        @Test
        @DisplayName("null is accepted (field is optional)")
        void null_accepted() {
            assertThat(WithholdingRate.of(null)).isNull();
        }
    }

    @Nested
    @DisplayName("invariant violation")
    class InvalidConstruction {

        @ParameterizedTest(name = "negative value → rejected ({0})")
        @ValueSource(strings = {"-0.01", "-1.00", "-100.00"})
        @DisplayName("value < 0 → InvalidWithholdingRateException")
        void negative_rejected(String candidate) {
            assertThatThrownBy(() -> WithholdingRate.of(new BigDecimal(candidate)))
                    .isInstanceOf(InvalidWithholdingRateException.class)
                    .satisfies(ex -> assertThat(((InvalidWithholdingRateException) ex).reason())
                            .isEqualTo("negative"));
        }

        @ParameterizedTest(name = "value > 100 → rejected ({0})")
        @ValueSource(strings = {"100.01", "150.00", "1000.00"})
        @DisplayName("value > 100 → InvalidWithholdingRateException")
        void aboveHundred_rejected(String candidate) {
            assertThatThrownBy(() -> WithholdingRate.of(new BigDecimal(candidate)))
                    .isInstanceOf(InvalidWithholdingRateException.class)
                    .satisfies(ex -> assertThat(((InvalidWithholdingRateException) ex).reason())
                            .isEqualTo("above 100"));
        }

        @ParameterizedTest(name = "more than 2 decimals → rejected ({0})")
        @ValueSource(strings = {"15.001", "15.555", "0.0001"})
        @DisplayName("scale > 2 → InvalidWithholdingRateException")
        void tooManyDecimals_rejected(String candidate) {
            assertThatThrownBy(() -> WithholdingRate.of(new BigDecimal(candidate)))
                    .isInstanceOf(InvalidWithholdingRateException.class)
                    .satisfies(ex -> assertThat(((InvalidWithholdingRateException) ex).reason())
                            .isEqualTo("more than 2 decimals"));
        }
    }

    @Nested
    @DisplayName("equality (record semantics)")
    class Equality {

        @Test
        @DisplayName("two WithholdingRate with the same value are equal")
        void equality_byValue() {
            WithholdingRate a = WithholdingRate.of(new BigDecimal("15.00"));
            WithholdingRate b = WithholdingRate.of(new BigDecimal("15.00"));
            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }

        @Test
        @DisplayName("two WithholdingRate with different values are not equal")
        void inequality_byValue() {
            assertThat(WithholdingRate.of(new BigDecimal("15.00")))
                    .isNotEqualTo(WithholdingRate.of(new BigDecimal("21.00")));
        }
    }

    @Nested
    @DisplayName("bypass construction (new WithholdingRate(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new WithholdingRate(null) succeeds and wraps null in a non-null instance")
        void acceptsNull() {
            WithholdingRate w = new WithholdingRate(null);
            assertThat(w).isNotNull();
            assertThat(w.value()).isNull();
        }

        @Test
        @DisplayName("new WithholdingRate(negative) succeeds — bypass preserves negative verbatim")
        void acceptsNegative() {
            WithholdingRate w = new WithholdingRate(new BigDecimal("-5.00"));
            assertThat(w.value()).isEqualByComparingTo(new BigDecimal("-5.00"));
        }

        @Test
        @DisplayName("new WithholdingRate(above 100) succeeds — bypass preserves > 100 verbatim")
        void acceptsAboveHundred() {
            WithholdingRate w = new WithholdingRate(new BigDecimal("150.00"));
            assertThat(w.value()).isEqualByComparingTo(new BigDecimal("150.00"));
        }

        @Test
        @DisplayName("new WithholdingRate(scale > 2) succeeds — bypass does NOT normalise scale")
        void doesNotNormaliseScale() {
            WithholdingRate w = new WithholdingRate(new BigDecimal("15.5"));
            assertThat(w.value().scale()).isEqualTo(1);
            assertThat(w.value()).isEqualByComparingTo(new BigDecimal("15.5"));
        }
    }
}