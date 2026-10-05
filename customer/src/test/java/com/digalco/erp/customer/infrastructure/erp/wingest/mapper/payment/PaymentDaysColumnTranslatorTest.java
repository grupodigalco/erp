package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.payment;

import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntityPaymentMethod;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentDay;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentDays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("PaymentDaysColumnTranslator (apply path + read path)")
class PaymentDaysColumnTranslatorTest {

    @Nested
    @DisplayName("toColumn: apply path — PaymentDays VO → diapag1 / diapag2 Wingest columns")
    class ToColumn {

        @Test
        @DisplayName("null PaymentDays → diapag1 = 0 and diapag2 = 0 (DDL absent sentinel)")
        void toColumn_null_paymentDays_collapses_diapag1_and_diapag2_to_zero() {
            CustomerEntityPaymentMethod w = new CustomerEntityPaymentMethod();

            PaymentDaysColumnTranslator.toColumn(w, null);

            assertThat(w.getDiapag1()).isEqualTo(0);
            assertThat(w.getDiapag2()).isEqualTo(0);
        }

        @Test
        @DisplayName("empty PaymentDays → diapag1 = 0 and diapag2 = 0 (size 0 arm of the switch)")
        void toColumn_empty_paymentDays_collapses_diapag1_and_diapag2_to_zero() {
            CustomerEntityPaymentMethod w = new CustomerEntityPaymentMethod();

            PaymentDaysColumnTranslator.toColumn(w, PaymentDays.of(List.of()));

            assertThat(w.getDiapag1()).isEqualTo(0);
            assertThat(w.getDiapag2()).isEqualTo(0);
        }

        @Test
        @DisplayName("single payment day → diapag1 = day, diapag2 = 0")
        void toColumn_single_payment_day_lands_in_diapag1_diapag2_zero() {
            CustomerEntityPaymentMethod w = new CustomerEntityPaymentMethod();

            PaymentDaysColumnTranslator.toColumn(w, PaymentDays.of(List.of(15)));

            assertThat(w.getDiapag1()).isEqualTo(15);
            assertThat(w.getDiapag2()).isEqualTo(0);
        }

        @Test
        @DisplayName("two payment days → diapag1 = first, diapag2 = second (insertion order)")
        void toColumn_two_payment_days_land_in_diapag1_and_diapag2() {
            CustomerEntityPaymentMethod w = new CustomerEntityPaymentMethod();

            PaymentDaysColumnTranslator.toColumn(w, PaymentDays.of(List.of(5, 25)));

            assertThat(w.getDiapag1()).isEqualTo(5);
            assertThat(w.getDiapag2()).isEqualTo(25);
        }

        @Test
        @DisplayName("three payment days → IllegalStateException per WingestCustomerGateway guard")
        void toColumn_three_payment_days_throws_IllegalStateException_per_gateway_guard() {
            CustomerEntityPaymentMethod w = new CustomerEntityPaymentMethod();

            assertThatThrownBy(() ->
                    PaymentDaysColumnTranslator.toColumn(w, PaymentDays.of(List.of(5, 15, 25))))
                    .as("size > 2 is a defensive guard — caught upstream by WingestCustomerGateway")
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("paymentDays.size() > 2");
        }
    }

    @Nested
    @DisplayName("toDomain: read path — diapag1 / diapag2 Wingest columns → PaymentDays VO")
    class ToDomain {

        @Test
        @DisplayName("diapag1 = 0 and diapag2 = 0 → null PaymentDays (DDL absent sentinel)")
        void toDomain_both_diapags_zero_collapses_to_null_paymentDays() {
            CustomerEntityPaymentMethod w = new CustomerEntityPaymentMethod();
            w.setDiapag1(0);
            w.setDiapag2(0);

            PaymentDays days = PaymentDaysColumnTranslator.toDomain(w);

            assertThat(days).isNull();
        }

        @Test
        @DisplayName("diapag1 nonzero and diapag2 = 0 → single-element PaymentDays")
        void toDomain_diapag1_nonzero_and_diapag2_zero_collapses_to_single_day_list() {
            CustomerEntityPaymentMethod w = new CustomerEntityPaymentMethod();
            w.setDiapag1(15);
            w.setDiapag2(0);

            PaymentDays days = PaymentDaysColumnTranslator.toDomain(w);

            assertThat(days).isNotNull();
            assertThat(days.values())
                    .extracting(PaymentDay::value)
                    .containsExactly(15);
        }

        @Test
        @DisplayName("diapag1 = 0 and diapag2 nonzero → single-element PaymentDays (diapag2 wins)")
        void toDomain_diapag1_zero_and_diapag2_nonzero_collapses_to_single_day_list() {
            CustomerEntityPaymentMethod w = new CustomerEntityPaymentMethod();
            w.setDiapag1(0);
            w.setDiapag2(25);

            PaymentDays days = PaymentDaysColumnTranslator.toDomain(w);

            assertThat(days).isNotNull();
            assertThat(days.values())
                    .extracting(PaymentDay::value)
                    .containsExactly(25);
        }

        @Test
        @DisplayName("diapag1 nonzero and diapag2 nonzero → two-element PaymentDays")
        void toDomain_both_diapags_nonzero_collapses_to_two_day_list() {
            CustomerEntityPaymentMethod w = new CustomerEntityPaymentMethod();
            w.setDiapag1(5);
            w.setDiapag2(25);

            PaymentDays days = PaymentDaysColumnTranslator.toDomain(w);

            assertThat(days).isNotNull();
            assertThat(days.values())
                    .extracting(PaymentDay::value)
                    .containsExactly(5, 25);
        }

        @Test
        @DisplayName("diapag1 null and diapag2 null → null PaymentDays (defensive: no NPE)")
        void toDomain_both_diapags_null_collapses_to_null_paymentDays() {
            CustomerEntityPaymentMethod w = new CustomerEntityPaymentMethod();
            w.setDiapag1(null);
            w.setDiapag2(null);

            PaymentDays days = PaymentDaysColumnTranslator.toDomain(w);

            assertThat(days).isNull();
        }

        @Test
        @DisplayName("diapag1 null and diapag2 nonzero → single-element PaymentDays from diapag2")
        void toDomain_diapag1_null_and_diapag2_nonzero_collapses_to_single_day_list() {
            CustomerEntityPaymentMethod w = new CustomerEntityPaymentMethod();
            w.setDiapag1(null);
            w.setDiapag2(25);

            PaymentDays days = PaymentDaysColumnTranslator.toDomain(w);

            assertThat(days).isNotNull();
            assertThat(days.values())
                    .extracting(PaymentDay::value)
                    .containsExactly(25);
        }
    }

    @Nested
    @DisplayName("Round-trip: toColumn then toDomain reconstructs the original PaymentDays")
    class RoundTrip {

        @ParameterizedTest(name = "single day {0} round-trips via diapag1")
        @CsvSource({"1", "15", "28", "31"})
        void roundTrip_single_day_via_diapag1(int day) {
            CustomerEntityPaymentMethod w = new CustomerEntityPaymentMethod();
            PaymentDays original = PaymentDays.of(List.of(day));

            PaymentDaysColumnTranslator.toColumn(w, original);
            PaymentDays rebuilt = PaymentDaysColumnTranslator.toDomain(w);

            assertThat(rebuilt.values())
                    .extracting(PaymentDay::value)
                    .containsExactly(day);
        }

        @ParameterizedTest(name = "two days {0} and {1} round-trip via diapag1 + diapag2")
        @CsvSource({
                "1, 2",
                "5, 25",
                "10, 20",
                "1, 31"
        })
        void roundTrip_two_days_via_diapag1_and_diapag2(int d1, int d2) {
            CustomerEntityPaymentMethod w = new CustomerEntityPaymentMethod();
            PaymentDays original = PaymentDays.of(List.of(d1, d2));

            PaymentDaysColumnTranslator.toColumn(w, original);
            PaymentDays rebuilt = PaymentDaysColumnTranslator.toDomain(w);

            assertThat(rebuilt.values())
                    .extracting(PaymentDay::value)
                    .containsExactly(d1, d2);
        }

        @Test
        @DisplayName("null PaymentDays round-trips to null PaymentDays")
        void roundTrip_null_paymentDays_collapses_to_null() {
            CustomerEntityPaymentMethod w = new CustomerEntityPaymentMethod();

            PaymentDaysColumnTranslator.toColumn(w, null);
            PaymentDays rebuilt = PaymentDaysColumnTranslator.toDomain(w);

            assertThat(rebuilt).isNull();
        }
    }
}