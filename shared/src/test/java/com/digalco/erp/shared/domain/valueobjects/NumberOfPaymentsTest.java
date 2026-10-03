package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidNumberOfPaymentsException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link NumberOfPayments}.
 * <p>
 * The VO wraps the number of payment installments / maturities the
 * customer carries on a payment schedule (Wingest's {@code NUMPAG}
 * column, {@code numeric(3,0)}). The validated factory enforces
 * {@code [1, 999]} — aligned with the DDL column. The canonical
 * constructor is the bypass (ADR-007) used by the Entity → Domain
 * mapper; it accepts any {@code int} including out-of-range values.
 */
@DisplayName("NumberOfPayments value object")
class NumberOfPaymentsTest {

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("typical 2 (Recibo 30/60 días) is preserved")
        void typical_preserved() {
            assertThat(NumberOfPayments.create(2).value()).isEqualTo(2);
        }

        @Test
        @DisplayName("1 (single payment — Recibo 30 días) is accepted")
        void one_accepted() {
            assertThat(NumberOfPayments.create(1).value()).isOne();
        }

        @Test
        @DisplayName("boundary 999 is accepted (inclusive upper bound, matches numeric(3,0))")
        void upperBoundary_accepted() {
            assertThat(NumberOfPayments.create(999).value()).isEqualTo(999);
        }

        @Test
        @DisplayName("two instances with the same value are equal (record semantics)")
        void equality_byValue() {
            assertThat(NumberOfPayments.create(2))
                    .isEqualTo(NumberOfPayments.create(2))
                    .hasSameHashCodeAs(NumberOfPayments.create(2));
        }
    }

    @Nested
    @DisplayName("invariant violation")
    class InvalidConstruction {

        @ParameterizedTest
        @ValueSource(ints = {0, -1, -30, -999})
        @DisplayName("non-positive value → InvalidNumberOfPaymentsException(value)")
        void nonPositive_rejected(int value) {
            assertThatThrownBy(() -> NumberOfPayments.create(value))
                    .isInstanceOf(InvalidNumberOfPaymentsException.class)
                    .satisfies(ex -> assertThat(((InvalidNumberOfPaymentsException) ex).value())
                            .isEqualTo(value));
        }

        @ParameterizedTest
        @ValueSource(ints = {1000, 9999, 100_000})
        @DisplayName("value > 999 → InvalidNumberOfPaymentsException(value)")
        void aboveMax_rejected(int value) {
            assertThatThrownBy(() -> NumberOfPayments.create(value))
                    .isInstanceOf(InvalidNumberOfPaymentsException.class)
                    .satisfies(ex -> assertThat(((InvalidNumberOfPaymentsException) ex).value())
                            .isEqualTo(value));
        }
    }

    @Nested
    @DisplayName("bypass construction (new NumberOfPayments(value))")
    class BypassConstruction {

        @Test
        @DisplayName("new NumberOfPayments(0) succeeds — bypass accepts out-of-range values")
        void bypass_acceptsZero() {
            assertThat(new NumberOfPayments(0).value()).isZero();
        }

        @Test
        @DisplayName("new NumberOfPayments(-5) succeeds — bypass accepts negatives")
        void bypass_acceptsNegative() {
            assertThat(new NumberOfPayments(-5).value()).isEqualTo(-5);
        }

        @Test
        @DisplayName("new NumberOfPayments(9999) succeeds — bypass accepts above-max values")
        void bypass_acceptsAboveMax() {
            assertThat(new NumberOfPayments(9999).value()).isEqualTo(9999);
        }
    }
}
