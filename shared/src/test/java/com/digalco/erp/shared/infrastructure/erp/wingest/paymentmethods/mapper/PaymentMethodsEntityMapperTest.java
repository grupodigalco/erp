package com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.mapper;

import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.entity.PaymentMethodsEntity;
import com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.entity.PaymentMethodsEntityMother;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

@DisplayName("PaymentMethodsEntityMapper (entity -> projection)")
class PaymentMethodsEntityMapperTest {

    @Nested
    @DisplayName("toProjection")
    class ToProjection {

        @Test
        @DisplayName("maps forpag, des, recimp verbatim to the projection record")
        void mapsPaymentMethodCodeDescriptionRecalculateToProjectionVerbatim() {
            PaymentMethodsEntity e = PaymentMethodsEntityMother.aValidPaymentMethodRow()
                    .withForpag("00")
                    .withDes("30-day Receipt")
                    .withRecimp(true)
                    .build();

            PaymentMethodProjection p = PaymentMethodsEntityMapper.toProjection(e);

            assertThat(p.paymentMethodCode()).isEqualTo("00");
            assertThat(p.description()).isEqualTo("30-day Receipt");
            assertThat(p.recalculatePayments()).isTrue();
        }

        @Test
        @DisplayName("honours every Mother builder variation end-to-end")
        void mapsWithBuilderVariations() {
            // Different row, exercising the builder's fluent overrides.
            PaymentMethodsEntity e = PaymentMethodsEntityMother.aValidPaymentMethodRow()
                    .withForpag("01")
                    .withDes("Bank transfer")
                    .withRecimp(false)
                    .build();

            PaymentMethodProjection p = PaymentMethodsEntityMapper.toProjection(e);

            assertThat(p.paymentMethodCode()).isEqualTo("01");
            assertThat(p.description()).isEqualTo("Bank transfer");
            assertThat(p.recalculatePayments()).isFalse();
        }

        @Test
        @DisplayName("trims leading/trailing whitespace on forpag defensively (two-layer trim, design §8.2)")
        void trimsForpagWhenEntityHasTrailingSpaces() {
            // Simulates the @Id-bypasses-@Convert path: a padded char(2) value
            // reaching the mapper raw. The mapper's safeTrim compensates.
            PaymentMethodsEntity e = PaymentMethodsEntityMother.aValidPaymentMethodRow()
                    .withForpag(" 99 ")
                    .withDes("Cash on delivery")
                    .withRecimp(true)
                    .build();

            PaymentMethodProjection p = PaymentMethodsEntityMapper.toProjection(e);

            assertThat(p.paymentMethodCode()).isEqualTo("99");
        }

        @Test
        @DisplayName("does NOT trim des — varchar preserves the stored value verbatim")
        void descriptionIsNotTrimmed() {
            // varchar(100) MUST NOT trim (design §6.1, mirror P-§6.1 postal-codes
            // precedent). Leading/trailing spaces are part of the stored value.
            PaymentMethodsEntity e = PaymentMethodsEntityMother.aValidPaymentMethodRow()
                    .withForpag("02")
                    .withDes(" Cash ")
                    .withRecimp(false)
                    .build();

            PaymentMethodProjection p = PaymentMethodsEntityMapper.toProjection(e);

            assertThat(p.description()).isEqualTo(" Cash ");
        }

        @Test
        @DisplayName("recimp boolean round-trips both true and false (no truthy coercion)")
        void recalculatePaymentsTrueAndFalseRoundTrip() {
            PaymentMethodsEntity recalculateTrue = PaymentMethodsEntityMother.aValidPaymentMethodRow()
                    .withForpag("00")
                    .withDes("30-day Receipt")
                    .withRecimp(true)
                    .build();
            PaymentMethodsEntity recalculateFalse = PaymentMethodsEntityMother.aValidPaymentMethodRow()
                    .withForpag("01")
                    .withDes("Direct debit")
                    .withRecimp(false)
                    .build();

            assertThat(PaymentMethodsEntityMapper.toProjection(recalculateTrue).recalculatePayments()).isTrue();
            assertThat(PaymentMethodsEntityMapper.toProjection(recalculateFalse).recalculatePayments()).isFalse();
        }

        @Test
        @DisplayName("rejects a null entity with NullPointerException — defends against caller misuse")
        void nullEntityRejected() {
            // The mapper must surface NPE on a null entity rather than producing
            // a half-populated projection. Objects.requireNonNull semantics.
            assertThatNullPointerException()
                    .isThrownBy(() -> PaymentMethodsEntityMapper.toProjection(null));
        }
    }
}