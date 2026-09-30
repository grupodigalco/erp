package com.digalco.erp.shared.infrastructure.external.wingest.paymentmethods.mapper;

import com.digalco.erp.shared.infrastructure.external.wingest.paymentmethods.entity.PaymentMethodsEntity;
import com.digalco.erp.shared.infrastructure.external.wingest.paymentmethods.entity.PaymentMethodsEntityMother;
import com.digalco.erp.shared.infrastructure.external.projection.PaymentMethodProjection;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * Unit tests for {@link PaymentMethodsEntityMapper}.
 * <p>
 * Pure unit tests &mdash; no Spring, no JPA, no Mockito. The mapper is the
 * single point that converts the JPA mirror (entity) into the reference-data
 * projection, so it carries two structural responsibilities:
 * <ol>
 *   <li>Defensive trim on {@code forpag} &mdash; the {@code @Id} field
 *       bypasses the JPA {@code TrimmedStringConverter} (JPA restriction per
 *       design &sect;8.2), so the mapper trims as the second layer.</li>
 *   <li>Verbatim carry of {@code des} (varchar &mdash; must NOT be trimmed)
 *       and {@code recimp} (boolean).</li>
 * </ol>
 * Maps to REQ-PML-4 (projection shape) and REQ-PML-7 (defensive trim + no
 * setters on the projection). The mapper exposes ONLY {@code toProjection}
 * &mdash; no {@code toJpa}, per ADR-005 &sect;"Reference-data projections"
 * (the {@code forpag} table is reference data, the bridge never writes
 * to it).
 */
@DisplayName("PaymentMethodsEntityMapper (entity -> projection)")
class PaymentMethodsEntityMapperTest {

    @Nested
    @DisplayName("toProjection")
    class ToProjection {

        @Test
        @DisplayName("maps forpag, des, recimp verbatim to the projection record")
        void mapsForpagDesRecimpToProjectionVerbatim() {
            PaymentMethodsEntity e = PaymentMethodsEntityMother.aValidPaymentMethodRow()
                    .withForpag("00")
                    .withDes("30-day Receipt")
                    .withRecimp(true)
                    .build();

            PaymentMethodProjection p = PaymentMethodsEntityMapper.toProjection(e);

            assertThat(p.forpag()).isEqualTo("00");
            assertThat(p.des()).isEqualTo("30-day Receipt");
            assertThat(p.recimp()).isTrue();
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

            assertThat(p.forpag()).isEqualTo("01");
            assertThat(p.des()).isEqualTo("Bank transfer");
            assertThat(p.recimp()).isFalse();
        }

        @Test
        @DisplayName("trims leading/trailing whitespace on forpag defensively (two-layer trim, design §8.2)")
        void trimmedForpagWhenEntityHasTrailingSpaces() {
            // Simulates the @Id-bypasses-@Convert path: a padded char(2) value
            // reaching the mapper raw. The mapper's safeTrim compensates.
            PaymentMethodsEntity e = PaymentMethodsEntityMother.aValidPaymentMethodRow()
                    .withForpag(" 99 ")
                    .withDes("Cash on delivery")
                    .withRecimp(true)
                    .build();

            PaymentMethodProjection p = PaymentMethodsEntityMapper.toProjection(e);

            assertThat(p.forpag()).isEqualTo("99");
        }

        @Test
        @DisplayName("does NOT trim des — varchar preserves the stored value verbatim")
        void desIsNotTrimmed() {
            // varchar(100) MUST NOT trim (design §6.1, mirror P-§6.1 postal-codes
            // precedent). Leading/trailing spaces are part of the stored value.
            PaymentMethodsEntity e = PaymentMethodsEntityMother.aValidPaymentMethodRow()
                    .withForpag("02")
                    .withDes(" Cash ")
                    .withRecimp(false)
                    .build();

            PaymentMethodProjection p = PaymentMethodsEntityMapper.toProjection(e);

            assertThat(p.des()).isEqualTo(" Cash ");
        }

        @Test
        @DisplayName("recimp boolean round-trips both true and false (no truthy coercion)")
        void recimpTrueAndFalseRoundTrip() {
            PaymentMethodsEntity recimpTrue = PaymentMethodsEntityMother.aValidPaymentMethodRow()
                    .withForpag("00")
                    .withDes("30-day Receipt")
                    .withRecimp(true)
                    .build();
            PaymentMethodsEntity recimpFalse = PaymentMethodsEntityMother.aValidPaymentMethodRow()
                    .withForpag("01")
                    .withDes("Direct debit")
                    .withRecimp(false)
                    .build();

            assertThat(PaymentMethodsEntityMapper.toProjection(recimpTrue).recimp()).isTrue();
            assertThat(PaymentMethodsEntityMapper.toProjection(recimpFalse).recimp()).isFalse();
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