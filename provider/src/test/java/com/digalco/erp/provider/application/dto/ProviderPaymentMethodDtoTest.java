package com.digalco.erp.provider.application.dto;

import com.digalco.erp.provider.testutil.Provider3366;
import com.digalco.erp.shared.domain.valueobjects.payment.InvalidPaymentIntervalDaysException;
import com.digalco.erp.shared.domain.valueobjects.payment.NumberOfPayments;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentDay;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethod;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethodName;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("ProviderPaymentMethodDto.toDomain()")
class ProviderPaymentMethodDtoTest {

    @Nested
    @DisplayName("paymentDays ordering")
    class PaymentDaysOrdering {

        @Test
        @DisplayName("unsorted paymentDays in the DTO is sorted ascending by the domain VO")
        void unsortedSortedAscending() {
            ProviderPaymentMethodDto d = new ProviderPaymentMethodDto(
                    Provider3366.PAYMENT_METHOD_NAME, List.of(30, 5, 15), null, null);
            assertThat(d.toDomain().paymentDays().values())
                    .containsExactly(new PaymentDay(5), new PaymentDay(15), new PaymentDay(30));
        }

        @Test
        @DisplayName("null paymentDays is preserved as null (no NPE)")
        void nullPreserved() {
            assertThat(new ProviderPaymentMethodDto(
                    Provider3366.PAYMENT_METHOD_NAME, null, null, null).toDomain().paymentDays()).isNull();
        }
    }

    @Nested
    @DisplayName("installment-schedule fields")
    class InstallmentSchedule {

        @Test
        @DisplayName("'Recibo 30/60 días' → intervalDays=30, numberOfPayments=2")
        void recibo30_60() {
            ProviderPaymentMethodDto d = new ProviderPaymentMethodDto(
                    "Recibo 30/60 días", null, 30, 2);
            PaymentMethod pm = d.toDomain();
            assertThat(pm.intervalDays().value()).isEqualTo(30);
            assertThat(pm.numberOfPayments()).isEqualTo(NumberOfPayments.create(2));
        }

        @Test
        @DisplayName("intervalDays out of range → InvalidPaymentIntervalDaysException")
        void intervalDaysOutOfRange() {
            ProviderPaymentMethodDto d = new ProviderPaymentMethodDto(
                    Provider3366.PAYMENT_METHOD_NAME, null, 0, 2);
            assertThatThrownBy(d::toDomain)
                    .isInstanceOf(InvalidPaymentIntervalDaysException.class);
        }

        @Test
        @DisplayName("intervalDays and numberOfPayments independently optional (both null preserved)")
        void bothNullPreserved() {
            ProviderPaymentMethodDto d = new ProviderPaymentMethodDto(
                    Provider3366.PAYMENT_METHOD_NAME, null, null, null);
            PaymentMethod pm = d.toDomain();
            assertThat(pm.intervalDays()).isNull();
            assertThat(pm.numberOfPayments()).isNull();
        }
    }

    @Nested
    @DisplayName("from(domain) round-trip")
    class FromDomainRoundTrip {

        @Test
        @DisplayName("from(domain) followed by toDomain() returns an equivalent PaymentMethod")
        void from_domain_thenToDomain_returnsEquivalent() {
            PaymentMethod original = PaymentMethod.create(
                    PaymentMethodName.create(Provider3366.PAYMENT_METHOD_NAME), null, null, null);
            ProviderPaymentMethodDto dto = ProviderPaymentMethodDto.from(original);
            PaymentMethod rebuilt = dto.toDomain();
            assertThat(rebuilt.paymentMethod())
                    .isEqualTo(PaymentMethodName.create(Provider3366.PAYMENT_METHOD_NAME));
        }
    }
}
