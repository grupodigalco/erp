package com.digalco.erp.customer.application.dto;

import com.digalco.erp.customer.domain.valueobjects.CustomerPaymentMethod;
import com.digalco.erp.shared.domain.valueobjects.payment.InvalidPaymentIntervalDaysException;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentDay;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("CustomerPaymentMethodDto.toDomain()")
class CustomerPaymentMethodDtoTest {

    @Nested
    @DisplayName("paymentDays ordering")
    class PaymentDaysOrdering {

        @Test
        @DisplayName("unsorted paymentDays in the DTO is sorted ascending by the domain VO")
        void unsortedSortedAscending() {
            CustomerPaymentMethodDto d = new CustomerPaymentMethodDto(
                    "Recibo 30 días", List.of(30, 5, 15), null, null);
            assertThat(d.toDomain().paymentDays().values())
                    .containsExactly(new PaymentDay(5), new PaymentDay(15), new PaymentDay(30));
        }

        @Test
        @DisplayName("null paymentDays is preserved as null (no NPE)")
        void nullPreserved() {
            assertThat(new CustomerPaymentMethodDto("Contado", null, null, null).toDomain().paymentDays()).isNull();
        }
    }

    @Nested
    @DisplayName("installment-schedule fields")
    class InstallmentSchedule {

        @Test
        @DisplayName("'Recibo 30/60 días' → intervalDays=30, numberOfPayments=2")
        void recibo30_60() {
            CustomerPaymentMethodDto d = new CustomerPaymentMethodDto(
                    "Recibo 30/60 días", null, 30, 2);
            CustomerPaymentMethod pm = d.toDomain();
            assertThat(pm.intervalDays().value()).isEqualTo(30);
            assertThat(pm.numberOfPayments().value()).isEqualTo(2);
        }

        @Test
        @DisplayName("intervalDays out of range → InvalidPaymentIntervalDaysException")
        void intervalDaysOutOfRange() {
            CustomerPaymentMethodDto d = new CustomerPaymentMethodDto(
                    "Recibo 30 días", null, 0, 2);
            assertThatThrownBy(d::toDomain)
                    .isInstanceOf(InvalidPaymentIntervalDaysException.class);
        }

        @Test
        @DisplayName("intervalDays and numberOfPayments independently optional (both null preserved)")
        void bothNullPreserved() {
            CustomerPaymentMethodDto d = new CustomerPaymentMethodDto("Contado", null, null, null);
            CustomerPaymentMethod pm = d.toDomain();
            assertThat(pm.intervalDays()).isNull();
            assertThat(pm.numberOfPayments()).isNull();
        }
    }
}
