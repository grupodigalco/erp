package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.commercial;

import com.digalco.erp.sales.note.application.usecase.SalesNotePaymentDaysExceededException;
import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.valueobjects.SalesNoteId;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntity;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;
import com.digalco.erp.shared.domain.valueobjects.payment.NumberOfPayments;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentIntervalDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethod;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethodName;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("SalesNoteCommercialConditionsMapper (payment conditions columns <-> domain)")
class SalesNoteCommercialConditionsMapperTest {

    private static final String FORPAG_CODE = "00";
    private static final String PAYMENT_METHOD_DESCRIPTION = "Recibo 30 días";

    private static final PaymentMethodProjection PROJECTION =
            new PaymentMethodProjection(FORPAG_CODE, PAYMENT_METHOD_DESCRIPTION, true);

    @Nested
    @DisplayName("toDomain: the payment method rehydrated from the header")
    class ToDomain {

        @Test
        @DisplayName("the payment method name comes from the catalogue description, not from the forpag code")
        void toDomain_takes_the_name_from_the_projection_description() {
            SalesNoteEntity entity = anEntityWithPaymentConditions();

            PaymentMethod paymentMethod = SalesNoteCommercialConditionsMapper.toDomain(entity, PROJECTION);

            assertThat(paymentMethod.paymentMethod()).isNotNull();
            assertThat(paymentMethod.paymentMethod().value())
                    .as("the domain name is the catalogue description — never the technical forpag code")
                    .isEqualTo(PAYMENT_METHOD_DESCRIPTION);
            assertThat(paymentMethod.paymentMethod().value()).isNotEqualTo(FORPAG_CODE);
        }

        @Test
        @DisplayName("without a projection the payment method name stays absent")
        void toDomain_without_projection_leaves_the_name_absent() {
            SalesNoteEntity entity = anEntityWithPaymentConditions();

            PaymentMethod paymentMethod = SalesNoteCommercialConditionsMapper.toDomain(entity, null);

            assertThat(paymentMethod.paymentMethod())
                    .as("absence is null — the forpag code must never become the domain name")
                    .isNull();
            assertThat(paymentMethod.paymentMethod()).isNotEqualTo(PaymentMethodName.create(FORPAG_CODE));
        }

        @Test
        @DisplayName("a blank catalogue description leaves the payment method name absent")
        void toDomain_with_blank_description_leaves_the_name_absent() {
            SalesNoteEntity entity = anEntityWithPaymentConditions();
            PaymentMethodProjection blank = new PaymentMethodProjection(FORPAG_CODE, "   ", true);

            PaymentMethod paymentMethod = SalesNoteCommercialConditionsMapper.toDomain(entity, blank);

            assertThat(paymentMethod.paymentMethod())
                    .as("a blank description is absence — never a value object holding blanks")
                    .isNull();
        }

        @Test
        @DisplayName("the payment days and the interval are rehydrated from the columns")
        void toDomain_rehydrates_the_days_and_the_interval() {
            SalesNoteEntity entity = anEntityWithPaymentConditions();

            PaymentMethod paymentMethod = SalesNoteCommercialConditionsMapper.toDomain(entity, PROJECTION);

            assertThat(paymentMethod.paymentDays()).isNotNull();
            assertThat(paymentMethod.paymentDays().values())
                    .extracting(day -> day.value())
                    .containsExactly(10, 20);
            assertThat(paymentMethod.intervalDays()).isNotNull();
            assertThat(paymentMethod.intervalDays().value()).isEqualTo(30);
            assertThat(paymentMethod.numberOfPayments()).isNotNull();
            assertThat(paymentMethod.numberOfPayments().value()).isEqualTo(2);
        }

        @Test
        @DisplayName("a zero PRIPAG column collapses the interval to absent")
        void toDomain_pripag_zero_collapses_the_interval_to_absent() {
            SalesNoteEntity entity = anEntityWithPaymentConditions();
            entity.getCommercialConditions().setPripag(0);

            PaymentMethod paymentMethod = SalesNoteCommercialConditionsMapper.toDomain(entity, PROJECTION);

            assertThat(paymentMethod.intervalDays())
                    .as("pripag = 0 is the 'not informed' sentinel — the domain carries the absence")
                    .isNull();
        }

        @Test
        @DisplayName("a zero NUMPAG column collapses the number of payments to absent")
        void toDomain_numpag_zero_collapses_the_number_of_payments_to_absent() {
            SalesNoteEntity entity = anEntityWithPaymentConditions();
            entity.getCommercialConditions().setNumpag(0);

            PaymentMethod paymentMethod = SalesNoteCommercialConditionsMapper.toDomain(entity, PROJECTION);

            assertThat(paymentMethod.numberOfPayments())
                    .as("numpag = 0 is the 'not informed' sentinel — the domain carries the absence")
                    .isNull();
        }

        @Test
        @DisplayName("a negative PRIPAG column rehydrates the interval without throwing")
        void toDomain_negative_pripag_rehydrates_the_interval_without_throwing() {
            SalesNoteEntity entity = anEntityWithPaymentConditions();
            entity.getCommercialConditions().setPripag(-5);

            PaymentMethod paymentMethod = SalesNoteCommercialConditionsMapper.toDomain(entity, PROJECTION);

            assertThat(paymentMethod.intervalDays()).isNotNull();
            assertThat(paymentMethod.intervalDays().value())
                    .as("a legacy row with a negative interval is rehydrated verbatim — the read never throws")
                    .isEqualTo(-5);
        }

        @Test
        @DisplayName("a negative NUMPAG column rehydrates the number of payments without throwing")
        void toDomain_negative_numpag_rehydrates_the_number_of_payments_without_throwing() {
            SalesNoteEntity entity = anEntityWithPaymentConditions();
            entity.getCommercialConditions().setNumpag(-5);

            PaymentMethod paymentMethod = SalesNoteCommercialConditionsMapper.toDomain(entity, PROJECTION);

            assertThat(paymentMethod.numberOfPayments()).isNotNull();
            assertThat(paymentMethod.numberOfPayments().value())
                    .as("a legacy row with a negative number of payments is rehydrated verbatim — the read never throws")
                    .isEqualTo(-5);
        }
    }

    @Nested
    @DisplayName("toEntity: the payment conditions written into the header")
    class ToEntity {

        @Test
        @DisplayName("forpag is written verbatim from the parameter")
        void toEntity_writes_the_forpag_code_verbatim() {
            SalesNoteEntity entity = new SalesNoteEntity();

            SalesNoteCommercialConditionsMapper.toEntity(entity, aNote(2, 30, List.of(10, 20)), "30");

            assertThat(entity.getCommercialConditions().getForpag()).isEqualTo("30");
        }

        @Test
        @DisplayName("forpag is empty when no code is resolved")
        void toEntity_writes_an_empty_forpag_when_no_code_is_resolved() {
            SalesNoteEntity entity = new SalesNoteEntity();

            SalesNoteCommercialConditionsMapper.toEntity(entity, aNote(2, 30, List.of(10, 20)), null);

            assertThat(entity.getCommercialConditions().getForpag()).isEmpty();
        }

        @Test
        @DisplayName("numpag and pripag carry the count and the interval")
        void toEntity_writes_the_count_and_the_interval() {
            SalesNoteEntity entity = new SalesNoteEntity();

            SalesNoteCommercialConditionsMapper.toEntity(entity, aNote(2, 30, List.of(10, 20)), FORPAG_CODE);

            assertThat(entity.getCommercialConditions().getNumpag()).isEqualTo(2);
            assertThat(entity.getCommercialConditions().getPripag()).isEqualTo(30);
        }

        @Test
        @DisplayName("entpag carries the interval only for a payment plan")
        void toEntity_writes_the_interval_in_entpag_for_a_payment_plan() {
            SalesNoteEntity entity = new SalesNoteEntity();

            SalesNoteCommercialConditionsMapper.toEntity(entity, aNote(2, 30, List.of(10, 20)), FORPAG_CODE);

            assertThat(entity.getCommercialConditions().getEntpag()).isEqualTo(30);
        }

        @Test
        @DisplayName("entpag stays empty for a single payment")
        void toEntity_leaves_entpag_empty_for_a_single_payment() {
            SalesNoteEntity entity = new SalesNoteEntity();

            SalesNoteCommercialConditionsMapper.toEntity(entity, aNote(1, 30, List.of(10)), FORPAG_CODE);

            assertThat(entity.getCommercialConditions().getEntpag())
                    .as("a single payment has no interval to pace")
                    .isZero();
        }

        @Test
        @DisplayName("diapag1 and diapag2 carry the payment days")
        void toEntity_writes_the_payment_days() {
            SalesNoteEntity entity = new SalesNoteEntity();

            SalesNoteCommercialConditionsMapper.toEntity(entity, aNote(2, 30, List.of(10, 20)), FORPAG_CODE);

            assertThat(entity.getCommercialConditions().getDiapag1()).isEqualTo(10);
            assertThat(entity.getCommercialConditions().getDiapag2()).isEqualTo(20);
        }

        @Test
        @DisplayName("a single payment day leaves the second column empty")
        void toEntity_leaves_the_second_day_column_empty_for_a_single_day() {
            SalesNoteEntity entity = new SalesNoteEntity();

            SalesNoteCommercialConditionsMapper.toEntity(entity, aNote(1, 30, List.of(10)), FORPAG_CODE);

            assertThat(entity.getCommercialConditions().getDiapag1()).isEqualTo(10);
            assertThat(entity.getCommercialConditions().getDiapag2()).isZero();
        }

        @Test
        @DisplayName("absent payment days leave both day columns empty")
        void toEntity_leaves_both_day_columns_empty_without_payment_days() {
            SalesNoteEntity entity = new SalesNoteEntity();

            SalesNoteCommercialConditionsMapper.toEntity(entity, aNote(1, 30, null), FORPAG_CODE);

            assertThat(entity.getCommercialConditions().getDiapag1()).isZero();
            assertThat(entity.getCommercialConditions().getDiapag2()).isZero();
        }

        @Test
        @DisplayName("more than two payment days are rejected before the day columns are written")
        void toEntity_rejects_more_than_two_payment_days() {
            SalesNoteEntity entity = new SalesNoteEntity();

            assertThatThrownBy(() -> SalesNoteCommercialConditionsMapper.toEntity(
                    entity, aNote(3, 30, List.of(10, 20, 30)), FORPAG_CODE))
                    .isInstanceOf(SalesNotePaymentDaysExceededException.class)
                    .as("the business rule must surface, never the translator backstop")
                    .isNotInstanceOf(IllegalStateException.class);
        }
    }

    private static SalesNoteEntity anEntityWithPaymentConditions() {
        SalesNoteEntity entity = new SalesNoteEntity();
        entity.getCommercialConditions().setForpag(FORPAG_CODE);
        entity.getCommercialConditions().setNumpag(2);
        entity.getCommercialConditions().setPripag(30);
        entity.getCommercialConditions().setEntpag(30);
        entity.getCommercialConditions().setDiapag1(10);
        entity.getCommercialConditions().setDiapag2(20);
        return entity;
    }

    private static SalesNote aNote(int numberOfPayments, int intervalDays, List<Integer> rawDays) {
        PaymentDays days = rawDays == null ? null : PaymentDays.of(rawDays);
        PaymentMethod paymentMethod = PaymentMethod.create(
                PaymentMethodName.create(PAYMENT_METHOD_DESCRIPTION),
                days,
                PaymentIntervalDays.create(intervalDays),
                NumberOfPayments.create(numberOfPayments));
        return new SalesNote(new SalesNoteId(null, null), null, null, null, null, Optional.empty(), paymentMethod,
                BillingType.MONTHLY,
                null, null, null, null, null, List.of());
    }
}
