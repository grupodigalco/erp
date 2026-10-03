package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidCustomerException;
import com.digalco.erp.shared.domain.valueobjects.NumberOfPayments;
import com.digalco.erp.shared.domain.valueobjects.PaymentDays;
import com.digalco.erp.shared.domain.valueobjects.PaymentIntervalDays;
import com.digalco.erp.shared.domain.valueobjects.PaymentMethodName;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link CustomerPaymentMethod}.
 * <p>
 * The composite VO is a thin record over four sub-VOs:
 * <ul>
 *   <li>{@link PaymentMethodName} — mandatory, non-blank at VO level.</li>
 *   <li>{@link PaymentDays} — optional (most customers pay on a fixed
 *       offset from the invoice date and carry no payment-days list).</li>
 *   <li>{@link PaymentIntervalDays} — optional, the day gap between
 *       two consecutive installments (Wingest's {@code PRIPAG}).</li>
 *   <li>{@link NumberOfPayments} — optional, the total number of
 *       installments (Wingest's {@code NUMPAG}).</li>
 * </ul>
 * The two install-ment VOs are nullable independently of each other
 * AND of {@code paymentDays}; the composite performs no co-occurrence
 * invariant.
 */
@DisplayName("CustomerPaymentMethod composite VO")
class CustomerPaymentMethodTest {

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
            CustomerPaymentMethod m = CustomerPaymentMethod.create(
                    method(), days, interval(), count());
            assertThat(m.paymentMethod()).isEqualTo(method());
            assertThat(m.paymentDays()).isEqualTo(days);
            assertThat(m.intervalDays()).isEqualTo(interval());
            assertThat(m.numberOfPayments()).isEqualTo(count());
        }

        @Test
        @DisplayName("paymentDays may be null (field is optional)")
        void paymentDays_nullable() {
            CustomerPaymentMethod m = CustomerPaymentMethod.create(
                    method(), null, null, null);
            assertThat(m.paymentMethod()).isEqualTo(method());
            assertThat(m.paymentDays()).isNull();
            assertThat(m.intervalDays()).isNull();
            assertThat(m.numberOfPayments()).isNull();
        }

        @Test
        @DisplayName("intervalDays and numberOfPayments may be set independently of paymentDays")
        void intervalAndCount_independentFromPaymentDays() {
            CustomerPaymentMethod m = CustomerPaymentMethod.create(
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
        @DisplayName("null paymentMethod → InvalidCustomerException(paymentMethod)")
        void nullPaymentMethod_rejected() {
            assertThatThrownBy(() -> CustomerPaymentMethod.create(null, null, null, null))
                    .isInstanceOf(InvalidCustomerException.class)
                    .satisfies(ex -> assertThat(((InvalidCustomerException) ex).fieldName())
                            .isEqualTo("paymentMethod"));
        }
    }

    @Nested
    @DisplayName("bypass construction (new CustomerPaymentMethod(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new CustomerPaymentMethod(null, null, null, null) accepts all-nulls verbatim")
        void acceptsAllNulls() {
            CustomerPaymentMethod m = new CustomerPaymentMethod(null, null, null, null);
            assertThat(m.paymentMethod()).isNull();
            assertThat(m.paymentDays()).isNull();
            assertThat(m.intervalDays()).isNull();
            assertThat(m.numberOfPayments()).isNull();
        }

        @Test
        @DisplayName("new CustomerPaymentMethod preserves a blank-allowed paymentMethod VO verbatim")
        void preservesVerbatim() {
            PaymentMethodName blank = new PaymentMethodName("   ");
            CustomerPaymentMethod m = new CustomerPaymentMethod(blank, null, null, null);
            assertThat(m.paymentMethod().value()).isEqualTo("   ");
        }
    }
}