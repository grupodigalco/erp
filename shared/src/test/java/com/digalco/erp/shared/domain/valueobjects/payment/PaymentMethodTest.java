package com.digalco.erp.shared.domain.valueobjects.payment;

import com.digalco.erp.shared.domain.exception.InvalidPaymentMethodException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("PaymentMethod composite VO")
class PaymentMethodTest {

    private static PaymentMethodName method() {
        return PaymentMethodName.create("Recibo 30 días");
    }

    private static PaymentIntervalDays interval() {
        return PaymentIntervalDays.create(30);
    }

    private static NumberOfPayments count() {
        return NumberOfPayments.create(2);
    }

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("create(...) builds the record preserving all four sub-VOs")
        void factory_preservesAllSubVOs() {
            PaymentDays days = PaymentDays.of(List.of(15, 30));
            PaymentMethod m = PaymentMethod.create(
                    method(), days, interval(), count());
            assertThat(m.paymentMethod()).isEqualTo(method());
            assertThat(m.paymentDays()).isEqualTo(days);
            assertThat(m.intervalDays()).isEqualTo(interval());
            assertThat(m.numberOfPayments()).isEqualTo(count());
        }

        @Test
        @DisplayName("paymentDays may be null (field is optional)")
        void paymentDays_nullable() {
            PaymentMethod m = PaymentMethod.create(
                    method(), null, null, null);
            assertThat(m.paymentMethod()).isEqualTo(method());
            assertThat(m.paymentDays()).isNull();
            assertThat(m.intervalDays()).isNull();
            assertThat(m.numberOfPayments()).isNull();
        }

        @Test
        @DisplayName("intervalDays and numberOfPayments may be set independently of paymentDays")
        void intervalAndCount_independentFromPaymentDays() {
            PaymentMethod m = PaymentMethod.create(
                    method(), null, interval(), count());
            assertThat(m.paymentDays()).isNull();
            assertThat(m.intervalDays()).isEqualTo(interval());
            assertThat(m.numberOfPayments()).isEqualTo(count());
        }
    }

    @Nested
    @DisplayName("null paymentMethod rejection")
    class NullPaymentMethod {

        @Test
        @DisplayName("null paymentMethod → InvalidPaymentMethodException(paymentMethod)")
        void nullPaymentMethod_rejected() {
            assertThatThrownBy(() -> PaymentMethod.create(null, null, null, null))
                    .isInstanceOf(InvalidPaymentMethodException.class)
                    .satisfies(ex -> assertThat(((InvalidPaymentMethodException) ex).fieldName())
                            .isEqualTo("paymentMethod"));
        }
    }

    @Nested
    @DisplayName("bypass construction (new PaymentMethod(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new PaymentMethod(null, null, null, null) accepts all-nulls verbatim")
        void acceptsAllNulls() {
            PaymentMethod m = new PaymentMethod(null, null, null, null);
            assertThat(m.paymentMethod()).isNull();
            assertThat(m.paymentDays()).isNull();
            assertThat(m.intervalDays()).isNull();
            assertThat(m.numberOfPayments()).isNull();
        }

        @Test
        @DisplayName("new PaymentMethod preserves a blank-allowed paymentMethod VO verbatim")
        void preservesVerbatim() {
            PaymentMethodName blank = new PaymentMethodName("   ");
            PaymentMethod m = new PaymentMethod(blank, null, null, null);
            assertThat(m.paymentMethod().value()).isEqualTo("   ");
        }
    }
}
