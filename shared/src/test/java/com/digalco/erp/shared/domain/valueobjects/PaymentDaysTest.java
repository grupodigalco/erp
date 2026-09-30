package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidPaymentDaysException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link PaymentDays}.
 * <p>
 * The VO enforces five invariants:
 * <ol>
 *   <li>{@code null} input is accepted (the field is optional) and yields
 *       a {@code null} result.</li>
 *   <li>An empty list is accepted (most customers carry no fixed payment
 *       days — they pay on a fixed offset from the invoice date).</li>
 *   <li>Every entry must satisfy {@code [1, 31]} (delegated to
 *       {@link PaymentDay}'s compact-constructor check).</li>
 *   <li>No duplicates.</li>
 *   <li>The stored list is sorted <strong>ascending</strong>, regardless
 *       of the order the caller supplied — "tiene que ser {5, 21}" is
 *       an invariant of the VO, not a request to the caller.</li>
 * </ol>
 */
@DisplayName("PaymentDays value object")
class PaymentDaysTest {

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("typical [15, 30] is preserved (already sorted)")
        void typical_preserved() {
            PaymentDays pd = PaymentDays.of(List.of(15, 30));
            assertThat(pd.values()).containsExactly(
                    new PaymentDay(15), new PaymentDay(30));
        }

        @Test
        @DisplayName("boundaries 1 and 31 are accepted (inclusive)")
        void boundaries_accepted() {
            assertThat(PaymentDays.of(List.of(1)).values())
                    .containsExactly(new PaymentDay(1));
            assertThat(PaymentDays.of(List.of(31)).values())
                    .containsExactly(new PaymentDay(31));
        }

        @Test
        @DisplayName("unsorted input is normalised to ascending order (the {21, 5} → {5, 21} rule)")
        void unsortedInput_sortedAscending() {
            assertThat(PaymentDays.of(List.of(21, 5)).values())
                    .containsExactly(new PaymentDay(5), new PaymentDay(21));
            assertThat(PaymentDays.of(List.of(30, 15, 5)).values())
                    .containsExactly(
                            new PaymentDay(5),
                            new PaymentDay(15),
                            new PaymentDay(30));
        }

        @Test
        @DisplayName("null is accepted (field is optional)")
        void null_accepted() {
            assertThat(PaymentDays.of(null)).isNull();
        }

        @ParameterizedTest
        @NullAndEmptySource
        @DisplayName("null or empty list is accepted (most customers have no fixed payment days)")
        void nullOrEmpty_accepted(List<Integer> input) {
            PaymentDays pd = PaymentDays.of(input);
            if (input == null) {
                assertThat(pd).isNull();
            } else {
                assertThat(pd.values()).isEmpty();
            }
        }

        @Test
        @DisplayName("stored list is unmodifiable (defensive copy)")
        void storedList_unmodifiable() {
            PaymentDays pd = PaymentDays.of(new ArrayList<>(List.of(15, 30)));
            assertThatThrownBy(() -> pd.values().add(new PaymentDay(20)))
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Nested
    @DisplayName("invariant violation")
    class InvalidConstruction {

        @Test
        @DisplayName("day 0 → InvalidPaymentDaysException(reason=\"outOfRange:0\")")
        void dayZero_rejected() {
            assertThatThrownBy(() -> PaymentDays.of(List.of(0)))
                    .isInstanceOf(InvalidPaymentDaysException.class)
                    .satisfies(ex -> assertThat(((InvalidPaymentDaysException) ex).reason())
                            .isEqualTo("outOfRange:0"));
        }

        @ParameterizedTest
        @ValueSource(ints = {32, 100, -1, -30})
        @DisplayName("out-of-range days → InvalidPaymentDaysException(reason=\"outOfRange:N\")")
        void outOfRange_rejected(int day) {
            assertThatThrownBy(() -> PaymentDays.of(List.of(day)))
                    .isInstanceOf(InvalidPaymentDaysException.class)
                    .satisfies(ex -> assertThat(((InvalidPaymentDaysException) ex).reason())
                            .isEqualTo("outOfRange:" + day));
        }

        @Test
        @DisplayName("null entry → InvalidPaymentDaysException(reason=\"null entry\")")
        void nullEntry_rejected() {
            List<Integer> withNull = new ArrayList<>();
            withNull.add(null);
            assertThatThrownBy(() -> PaymentDays.of(withNull))
                    .isInstanceOf(InvalidPaymentDaysException.class)
                    .satisfies(ex -> assertThat(((InvalidPaymentDaysException) ex).reason())
                            .isEqualTo("null entry"));
        }

        @Test
        @DisplayName("duplicates → InvalidPaymentDaysException(reason=\"duplicate:N\")")
        void duplicates_rejected() {
            assertThatThrownBy(() -> PaymentDays.of(Arrays.asList(15, 15)))
                    .isInstanceOf(InvalidPaymentDaysException.class)
                    .satisfies(ex -> assertThat(((InvalidPaymentDaysException) ex).reason())
                            .isEqualTo("duplicate:15"));
        }
    }

    @Nested
    @DisplayName("equality (record semantics over PaymentDay list)")
    class Equality {

        @Test
        @DisplayName("two PaymentDays with the same days are equal")
        void equality_byValue() {
            PaymentDays a = PaymentDays.of(List.of(15, 30));
            PaymentDays b = PaymentDays.of(List.of(15, 30));
            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }

        @Test
        @DisplayName("two PaymentDays with different days are not equal")
        void inequality_byValue() {
            assertThat(PaymentDays.of(List.of(15, 30)))
                    .isNotEqualTo(PaymentDays.of(List.of(15, 31)));
        }
    }

    @Nested
    @DisplayName("bypass construction (new PaymentDay / new PaymentDays)")
    class BypassConstruction {

        @Test
        @DisplayName("new PaymentDay(0) succeeds — bypass accepts out-of-range values")
        void paymentDay_acceptsZero() {
            assertThat(new PaymentDay(0).value()).isZero();
        }

        @Test
        @DisplayName("new PaymentDay(-5) succeeds — bypass accepts negatives")
        void paymentDay_acceptsNegative() {
            assertThat(new PaymentDay(-5).value()).isEqualTo(-5);
        }

        @Test
        @DisplayName("new PaymentDay(99) succeeds — bypass accepts values > 31")
        void paymentDay_acceptsAboveMax() {
            assertThat(new PaymentDay(99).value()).isEqualTo(99);
        }

        @Test
        @DisplayName("new PaymentDays accepts any List<PaymentDay> verbatim — no sort, no validation")
        void paymentDays_acceptsUnsortedList() {
            List<PaymentDay> input = List.of(new PaymentDay(30), new PaymentDay(5), new PaymentDay(15));
            PaymentDays pd = new PaymentDays(input);
            assertThat(pd.values()).containsExactly(
                    new PaymentDay(30), new PaymentDay(5), new PaymentDay(15));
        }

        @Test
        @DisplayName("new PaymentDays accepts duplicates verbatim")
        void paymentDays_acceptsDuplicates() {
            List<PaymentDay> input = List.of(new PaymentDay(15), new PaymentDay(15));
            PaymentDays pd = new PaymentDays(input);
            assertThat(pd.values()).containsExactly(new PaymentDay(15), new PaymentDay(15));
        }

        @Test
        @DisplayName("new PaymentDays accepts out-of-range PaymentDay instances verbatim")
        void paymentDays_acceptsOutOfRangePaymentDays() {
            List<PaymentDay> input = List.of(new PaymentDay(0), new PaymentDay(99));
            PaymentDays pd = new PaymentDays(input);
            assertThat(pd.values()).containsExactly(new PaymentDay(0), new PaymentDay(99));
        }
    }
}
