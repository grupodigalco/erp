package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidCustomerException;
import com.digalco.erp.shared.domain.valueobjects.PaymentDays;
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
 * The composite VO is a thin record over {@link PaymentMethodName}
 * (mandatory) and {@link PaymentDays} (optional). Tests cover the
 * happy path, the {@code null paymentMethod} rejection at the
 * aggregate level, and the bypass contract for Entity → Domain
 * reconstruction.
 */
@DisplayName("CustomerPaymentMethod composite VO")
class CustomerPaymentMethodTest {

    private static PaymentMethodName method() {
        return PaymentMethodName.create("Recibo 30 días");
    }

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("create(...) builds the record preserving both sub-VOs")
        void factory_preservesBothSubVOs() {
            PaymentDays days = PaymentDays.of(List.of(15, 30));
            CustomerPaymentMethod m = CustomerPaymentMethod.create(method(), days);
            assertThat(m.paymentMethod()).isEqualTo(method());
            assertThat(m.paymentDays()).isEqualTo(days);
        }

        @Test
        @DisplayName("paymentDays may be null (field is optional)")
        void paymentDays_nullable() {
            CustomerPaymentMethod m = CustomerPaymentMethod.create(method(), null);
            assertThat(m.paymentMethod()).isEqualTo(method());
            assertThat(m.paymentDays()).isNull();
        }
    }

    @Nested
    @DisplayName("null paymentMethod rejection")
    class NullPaymentMethod {

        @Test
        @DisplayName("null paymentMethod → InvalidCustomerException(paymentMethod)")
        void nullPaymentMethod_rejected() {
            assertThatThrownBy(() -> CustomerPaymentMethod.create(null, null))
                    .isInstanceOf(InvalidCustomerException.class)
                    .satisfies(ex -> assertThat(((InvalidCustomerException) ex).fieldName())
                            .isEqualTo("paymentMethod"));
        }
    }

    @Nested
    @DisplayName("bypass construction (new CustomerPaymentMethod(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new CustomerPaymentMethod(null, null) accepts all-nulls verbatim")
        void acceptsAllNulls() {
            CustomerPaymentMethod m = new CustomerPaymentMethod(null, null);
            assertThat(m.paymentMethod()).isNull();
            assertThat(m.paymentDays()).isNull();
        }

        @Test
        @DisplayName("new CustomerPaymentMethod preserves a blank-allowed paymentMethod VO verbatim")
        void preservesVerbatim() {
            PaymentMethodName blank = new PaymentMethodName("   ");
            CustomerPaymentMethod m = new CustomerPaymentMethod(blank, null);
            assertThat(m.paymentMethod().value()).isEqualTo("   ");
        }
    }
}