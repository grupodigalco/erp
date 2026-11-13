package com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.mapper;

import com.digalco.erp.shared.domain.valueobjects.payment.NumberOfPayments;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentDay;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentIntervalDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethod;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethodName;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("PaymentConditionsColumnTranslator (Wingest payment-condition columns <-> domain values)")
class PaymentConditionsColumnTranslatorTest {

    @Nested
    @DisplayName("numberOfPaymentsColumn / intervalColumn: the NUMPAG and PRIPAG values")
    class CountAndInterval {

        @Test
        @DisplayName("a null payment method yields zero columns")
        void null_payment_method_yields_zero_columns() {
            assertThat(PaymentConditionsColumnTranslator.numberOfPaymentsColumn((PaymentMethod) null)).isZero();
            assertThat(PaymentConditionsColumnTranslator.intervalColumn(null)).isZero();
        }

        @Test
        @DisplayName("an absent number of payments yields zero")
        void absent_number_of_payments_yields_zero() {
            PaymentMethod paymentMethod = aPaymentMethod(null, null, null);

            assertThat(PaymentConditionsColumnTranslator.numberOfPaymentsColumn(paymentMethod)).isZero();
        }

        @Test
        @DisplayName("an absent interval yields zero")
        void absent_interval_yields_zero() {
            PaymentMethod paymentMethod = aPaymentMethod(null, null, null);

            assertThat(PaymentConditionsColumnTranslator.intervalColumn(paymentMethod)).isZero();
        }

        @Test
        @DisplayName("the number of payments and the interval reach the columns verbatim")
        void count_and_interval_reach_the_columns_verbatim() {
            PaymentMethod paymentMethod = aPaymentMethod(List.of(15), 30, 2);

            assertThat(PaymentConditionsColumnTranslator.numberOfPaymentsColumn(paymentMethod)).isEqualTo(2);
            assertThat(PaymentConditionsColumnTranslator.intervalColumn(paymentMethod)).isEqualTo(30);
        }
    }

    @Nested
    @DisplayName("entryIntervalColumn: the ENTPAG gate")
    class EntryInterval {

        @Test
        @DisplayName("more than one payment writes the interval")
        void more_than_one_payment_writes_the_interval() {
            assertThat(PaymentConditionsColumnTranslator.entryIntervalColumn(2, 30)).isEqualTo(30);
        }

        @Test
        @DisplayName("a single payment writes no interval")
        void a_single_payment_writes_no_interval() {
            assertThat(PaymentConditionsColumnTranslator.entryIntervalColumn(1, 30)).isZero();
        }

        @Test
        @DisplayName("no payment writes no interval")
        void no_payment_writes_no_interval() {
            assertThat(PaymentConditionsColumnTranslator.entryIntervalColumn(0, 30)).isZero();
        }

        @Test
        @DisplayName("more than one payment without interval writes no interval")
        void more_than_one_payment_without_interval_writes_no_interval() {
            assertThat(PaymentConditionsColumnTranslator.entryIntervalColumn(2, 0)).isZero();
        }
    }

    @Nested
    @DisplayName("firstPaymentDayColumn / secondPaymentDayColumn: the DIAPAG1 and DIAPAG2 values")
    class PaymentDayColumns {

        @Test
        @DisplayName("a null payment method yields zero day columns")
        void null_payment_method_yields_zero_day_columns() {
            assertThat(PaymentConditionsColumnTranslator.firstPaymentDayColumn(null)).isZero();
            assertThat(PaymentConditionsColumnTranslator.secondPaymentDayColumn(null)).isZero();
        }

        @Test
        @DisplayName("absent payment days yield zero day columns")
        void absent_payment_days_yield_zero_day_columns() {
            PaymentMethod paymentMethod = aPaymentMethod(null, null, null);

            assertThat(PaymentConditionsColumnTranslator.firstPaymentDayColumn(paymentMethod)).isZero();
            assertThat(PaymentConditionsColumnTranslator.secondPaymentDayColumn(paymentMethod)).isZero();
        }

        @Test
        @DisplayName("a single payment day fills the first column and leaves the second empty")
        void a_single_payment_day_fills_the_first_column_only() {
            PaymentMethod paymentMethod = aPaymentMethod(List.of(15), null, null);

            assertThat(PaymentConditionsColumnTranslator.firstPaymentDayColumn(paymentMethod)).isEqualTo(15);
            assertThat(PaymentConditionsColumnTranslator.secondPaymentDayColumn(paymentMethod)).isZero();
        }

        @Test
        @DisplayName("two payment days fill both columns")
        void two_payment_days_fill_both_columns() {
            PaymentMethod paymentMethod = aPaymentMethod(List.of(5, 25), null, null);

            assertThat(PaymentConditionsColumnTranslator.firstPaymentDayColumn(paymentMethod)).isEqualTo(5);
            assertThat(PaymentConditionsColumnTranslator.secondPaymentDayColumn(paymentMethod)).isEqualTo(25);
        }

        @Test
        @DisplayName("more than two payment days is rejected")
        void more_than_two_payment_days_is_rejected() {
            PaymentMethod paymentMethod = aPaymentMethod(List.of(5, 15, 25), null, null);

            assertThatThrownBy(() -> PaymentConditionsColumnTranslator.firstPaymentDayColumn(paymentMethod))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("paymentDays.size() > 2");

            assertThatThrownBy(() -> PaymentConditionsColumnTranslator.secondPaymentDayColumn(paymentMethod))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("paymentDays.size() > 2");
        }
    }

    @Nested
    @DisplayName("paymentDays: the DIAPAG1 and DIAPAG2 columns back into the domain")
    class PaymentDaysReadSide {

        @Test
        @DisplayName("two absent columns yield no payment days")
        void two_absent_columns_yield_no_payment_days() {
            assertThat(PaymentConditionsColumnTranslator.paymentDays(null, null)).isNull();
            assertThat(PaymentConditionsColumnTranslator.paymentDays(0, 0)).isNull();
        }

        @Test
        @DisplayName("both columns carry the two payment days")
        void both_columns_carry_the_two_payment_days() {
            PaymentDays days = PaymentConditionsColumnTranslator.paymentDays(10, 20);

            assertThat(days).isNotNull();
            assertThat(days.values()).extracting(PaymentDay::value).containsExactly(10, 20);
        }

        @Test
        @DisplayName("an empty first column leaves only the second payment day")
        void an_empty_first_column_leaves_only_the_second_payment_day() {
            PaymentDays days = PaymentConditionsColumnTranslator.paymentDays(0, 20);

            assertThat(days).isNotNull();
            assertThat(days.values()).extracting(PaymentDay::value).containsExactly(20);
        }

        @Test
        @DisplayName("an empty second column leaves only the first payment day")
        void an_empty_second_column_leaves_only_the_first_payment_day() {
            PaymentDays days = PaymentConditionsColumnTranslator.paymentDays(10, 0);

            assertThat(days).isNotNull();
            assertThat(days.values()).extracting(PaymentDay::value).containsExactly(10);
        }

        @Test
        @DisplayName("out-of-range day columns rehydrate the days verbatim without throwing")
        void out_of_range_day_columns_rehydrate_the_days_without_throwing() {
            PaymentDays days = PaymentConditionsColumnTranslator.paymentDays(0, 45);

            assertThat(days).isNotNull();
            assertThat(days.values())
                    .as("a legacy row with a day outside 1..31 is rehydrated verbatim — the read never throws")
                    .extracting(PaymentDay::value).containsExactly(45);
        }

        @Test
        @DisplayName("two columns carrying the same day rehydrate both days without throwing")
        void two_columns_with_the_same_day_rehydrate_both_days_without_throwing() {
            PaymentDays days = PaymentConditionsColumnTranslator.paymentDays(15, 15);

            assertThat(days).isNotNull();
            assertThat(days.values())
                    .as("a legacy row repeating a day keeps both columns — no day is lost")
                    .extracting(PaymentDay::value).containsExactly(15, 15);
        }
    }

    @Nested
    @DisplayName("intervalDaysColumn / numberOfPaymentsColumn: the PRIPAG and NUMPAG columns back into the domain")
    class CountAndIntervalReadSide {

        @Test
        @DisplayName("an absent PRIPAG column yields no interval days")
        void absent_pripag_column_yields_no_interval_days() {
            assertThat(PaymentConditionsColumnTranslator.intervalDaysColumn(null)).isNull();
        }

        @Test
        @DisplayName("a zero PRIPAG column yields no interval days")
        void zero_pripag_column_yields_no_interval_days() {
            assertThat(PaymentConditionsColumnTranslator.intervalDaysColumn(0)).isNull();
        }

        @Test
        @DisplayName("a present PRIPAG column carries the interval days verbatim")
        void present_pripag_column_carries_the_interval_days() {
            assertThat(PaymentConditionsColumnTranslator.intervalDaysColumn(30)).isEqualTo(30);
        }

        @Test
        @DisplayName("a negative PRIPAG column reaches the value object unchanged")
        void negative_pripag_column_reaches_the_value_object() {
            assertThat(PaymentConditionsColumnTranslator.intervalDaysColumn(-5)).isEqualTo(-5);
        }

        @Test
        @DisplayName("an absent NUMPAG column yields no number of payments")
        void absent_numpag_column_yields_no_number_of_payments() {
            assertThat(PaymentConditionsColumnTranslator.numberOfPaymentsColumn((Integer) null)).isNull();
        }

        @Test
        @DisplayName("a zero NUMPAG column yields no number of payments")
        void zero_numpag_column_yields_no_number_of_payments() {
            assertThat(PaymentConditionsColumnTranslator.numberOfPaymentsColumn((Integer) 0)).isNull();
        }

        @Test
        @DisplayName("a present NUMPAG column carries the number of payments verbatim")
        void present_numpag_column_carries_the_number_of_payments() {
            assertThat(PaymentConditionsColumnTranslator.numberOfPaymentsColumn((Integer) 2)).isEqualTo(2);
        }

        @Test
        @DisplayName("a negative NUMPAG column reaches the value object unchanged")
        void negative_numpag_column_reaches_the_value_object() {
            assertThat(PaymentConditionsColumnTranslator.numberOfPaymentsColumn(Integer.valueOf(-5))).isEqualTo(-5);
        }
    }

    @Nested
    @DisplayName("round trip: the written columns rebuild the original payment days")
    class RoundTrip {

        @Test
        @DisplayName("a single payment day round-trips through the first column")
        void a_single_payment_day_round_trips() {
            PaymentMethod paymentMethod = aPaymentMethod(List.of(15), null, null);

            int first = PaymentConditionsColumnTranslator.firstPaymentDayColumn(paymentMethod);
            int second = PaymentConditionsColumnTranslator.secondPaymentDayColumn(paymentMethod);

            PaymentDays rebuilt = PaymentConditionsColumnTranslator.paymentDays(first, second);

            assertThat(rebuilt.values()).extracting(PaymentDay::value).containsExactly(15);
        }

        @Test
        @DisplayName("two payment days round-trip through both columns")
        void two_payment_days_round_trip() {
            PaymentMethod paymentMethod = aPaymentMethod(List.of(5, 25), null, null);

            int first = PaymentConditionsColumnTranslator.firstPaymentDayColumn(paymentMethod);
            int second = PaymentConditionsColumnTranslator.secondPaymentDayColumn(paymentMethod);

            PaymentDays rebuilt = PaymentConditionsColumnTranslator.paymentDays(first, second);

            assertThat(rebuilt.values()).extracting(PaymentDay::value).containsExactly(5, 25);
        }

        @Test
        @DisplayName("absent payment days round-trip to absent payment days")
        void absent_payment_days_round_trip_to_absence() {
            PaymentMethod paymentMethod = aPaymentMethod(null, null, null);

            int first = PaymentConditionsColumnTranslator.firstPaymentDayColumn(paymentMethod);
            int second = PaymentConditionsColumnTranslator.secondPaymentDayColumn(paymentMethod);

            assertThat(PaymentConditionsColumnTranslator.paymentDays(first, second)).isNull();
        }
    }

    private static PaymentMethod aPaymentMethod(List<Integer> rawDays, Integer intervalDays, Integer count) {
        PaymentDays days = rawDays == null ? null : PaymentDays.of(rawDays);
        PaymentIntervalDays interval = intervalDays == null ? null : PaymentIntervalDays.create(intervalDays);
        NumberOfPayments numberOfPayments = count == null ? null : NumberOfPayments.create(count);
        return PaymentMethod.create(PaymentMethodName.create("Recibo 30 días"), days, interval, numberOfPayments);
    }
}
