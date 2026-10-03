package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidPaymentIntervalDaysException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link PaymentIntervalDays}.
 * <p>
 * The VO wraps the number of days between two consecutive payment
 * installments (Wingest's {@code PRIPAG} column, {@code numeric(3,0)}).
 * The validated factory enforces {@code [1, 999]} — aligned with the
 * DDL column. The canonical constructor is the bypass (ADR-007) used
 * by the Entity → Domain mapper; it accepts any {@code int} including
 * out-of-range values.
 */
@DisplayName("PaymentIntervalDays value object")
class PaymentIntervalDaysTest {

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("typical 30 (Recibo 30 días) is preserved")
        void typical_preserved() {
            assertThat(PaymentIntervalDays.create(30).value()).isEqualTo(30);
        }

        @Test
        @DisplayName("boundary 1 is accepted (inclusive lower bound)")
        void lowerBoundary_accepted() {
            assertThat(PaymentIntervalDays.create(1).value()).isOne();
        }

        @Test
        @DisplayName("boundary 999 is accepted (inclusive upper bound, matches numeric(3,0))")
        void upperBoundary_accepted() {
            assertThat(PaymentIntervalDays.create(999).value()).isEqualTo(999);
        }

        @Test
        @DisplayName("two instances with the same value are equal (record semantics)")
        void equality_byValue() {
            assertThat(PaymentIntervalDays.create(30))
                    .isEqualTo(PaymentIntervalDays.create(30))
                    .hasSameHashCodeAs(PaymentIntervalDays.create(30));
        }
    }

    @Nested
    @DisplayName("invariant violation")
    class InvalidConstruction {

        @ParameterizedTest
        @ValueSource(ints = {0, -1, -30, -999})
        @DisplayName("non-positive value → InvalidPaymentIntervalDaysException(value)")
        void nonPositive_rejected(int value) {
            assertThatThrownBy(() -> PaymentIntervalDays.create(value))
                    .isInstanceOf(InvalidPaymentIntervalDaysException.class)
                    .satisfies(ex -> assertThat(((InvalidPaymentIntervalDaysException) ex).value())
                            .isEqualTo(value));
        }

        @ParameterizedTest
        @ValueSource(ints = {1000, 9999, 100_000})
        @DisplayName("value > 999 → InvalidPaymentIntervalDaysException(value)")
        void aboveMax_rejected(int value) {
            assertThatThrownBy(() -> PaymentIntervalDays.create(value))
                    .isInstanceOf(InvalidPaymentIntervalDaysException.class)
                    .satisfies(ex -> assertThat(((InvalidPaymentIntervalDaysException) ex).value())
                            .isEqualTo(value));
        }
    }

    @Nested
    @DisplayName("bypass construction (new PaymentIntervalDays(value))")
    class BypassConstruction {

        @Test
        @DisplayName("new PaymentIntervalDays(0) succeeds — bypass accepts out-of-range values")
        void bypass_acceptsZero() {
            assertThat(new PaymentIntervalDays(0).value()).isZero();
        }

        @Test
        @DisplayName("new PaymentIntervalDays(-5) succeeds — bypass accepts negatives")
        void bypass_acceptsNegative() {
            assertThat(new PaymentIntervalDays(-5).value()).isEqualTo(-5);
        }

        @Test
        @DisplayName("new PaymentIntervalDays(9999) succeeds — bypass accepts above-max values")
        void bypass_acceptsAboveMax() {
            assertThat(new PaymentIntervalDays(9999).value()).isEqualTo(9999);
        }
    }
}
