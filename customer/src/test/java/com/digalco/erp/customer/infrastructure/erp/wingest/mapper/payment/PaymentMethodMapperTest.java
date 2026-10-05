package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.payment;

import com.digalco.erp.customer.domain.valueobjects.CustomerPaymentMethod;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntityMother;
import com.digalco.erp.shared.domain.valueobjects.payment.NumberOfPayments;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentIntervalDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethodName;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("PaymentMethodMapper (apply path + read path)")
class PaymentMethodMapperTest {

    private static final String FORPAG = "01";

    @Nested
    @DisplayName("toEntity: apply path — domain VO → Wingest columns")
    class ToEntity {

        @Test
        @DisplayName("forpag is persisted verbatim from the forpagCode parameter (ignores VO name)")
        void toEntity_forpag_persists_input_forpag_code_verbatim() {
            CustomerPaymentMethod pm = aPaymentMethod()
                    .withPaymentMethodName("Recibo 30 días")
                    .build();

            CustomerEntity entity = new CustomerEntity();
            PaymentMethodMapper.toEntity(entity, pm, "99");

            assertThat(entity.getPaymentMethod().getForpag())
                    .as("forpag must mirror the WHOLE forpagCode string parameter verbatim")
                    .isEqualTo("99");
        }

        @Test
        @DisplayName("pripag is intervalDays.value() when intervalDays is present")
        void toEntity_pripag_is_intervalDays_value_when_present() {
            CustomerPaymentMethod pm = aPaymentMethod()
                    .withIntervalDays(30)
                    .build();

            CustomerEntity entity = new CustomerEntity();
            PaymentMethodMapper.toEntity(entity, pm, FORPAG);

            assertThat(entity.getPaymentMethod().getPripag()).isEqualTo(30);
        }

        @Test
        @DisplayName("pripag collapses to 0 when intervalDays is null (DDL default sentinel)")
        void toEntity_pripag_collapses_to_zero_when_intervalDays_null() {
            CustomerPaymentMethod pm = aPaymentMethod()
                    .withIntervalDays(null)
                    .build();

            CustomerEntity entity = new CustomerEntity();
            PaymentMethodMapper.toEntity(entity, pm, FORPAG);

            assertThat(entity.getPaymentMethod().getPripag())
                    .as("null intervalDays must collapse to 0 — DDL 'ausente' sentinel")
                    .isEqualTo(0);
        }

        @Test
        @DisplayName("numpag is numberOfPayments.value() when numberOfPayments is present")
        void toEntity_numpag_is_numberOfPayments_value_when_present() {
            CustomerPaymentMethod pm = aPaymentMethod()
                    .withNumberOfPayments(2)
                    .build();

            CustomerEntity entity = new CustomerEntity();
            PaymentMethodMapper.toEntity(entity, pm, FORPAG);

            assertThat(entity.getPaymentMethod().getNumpag()).isEqualTo(2);
        }

        @Test
        @DisplayName("numpag collapses to 0 when numberOfPayments is null (DDL default sentinel)")
        void toEntity_numpag_collapses_to_zero_when_numberOfPayments_null() {
            CustomerPaymentMethod pm = aPaymentMethod()
                    .withNumberOfPayments(null)
                    .build();

            CustomerEntity entity = new CustomerEntity();
            PaymentMethodMapper.toEntity(entity, pm, FORPAG);

            assertThat(entity.getPaymentMethod().getNumpag())
                    .as("null numberOfPayments must collapse to 0 — DDL 'ausente' sentinel")
                    .isEqualTo(0);
        }

        @Test
        @DisplayName("diapag1 / diapag2 are written via PaymentDaysColumnTranslator (seam)")
        void toEntity_diapag1_diapag2_persisted_via_PaymentDaysColumnTranslator() {
            CustomerPaymentMethod pm = aPaymentMethod()
                    .withPaymentDays(List.of(5, 25))
                    .build();

            CustomerEntity entity = new CustomerEntity();
            PaymentMethodMapper.toEntity(entity, pm, FORPAG);

            assertThat(entity.getPaymentMethod().getDiapag1()).isEqualTo(5);
            assertThat(entity.getPaymentMethod().getDiapag2()).isEqualTo(25);
        }

        @Test
        @DisplayName("pripag and numpag are independent: one present, the other null")
        void toEntity_pripag_and_numpag_are_independent() {
            CustomerPaymentMethod pm = aPaymentMethod()
                    .withIntervalDays(30)
                    .withNumberOfPayments(null)
                    .build();

            CustomerEntity entity = new CustomerEntity();
            PaymentMethodMapper.toEntity(entity, pm, FORPAG);

            assertThat(entity.getPaymentMethod().getPripag()).isEqualTo(30);
            assertThat(entity.getPaymentMethod().getNumpag()).isEqualTo(0);
        }
    }

    @Nested
    @DisplayName("toDomain: read path — Wingest columns → domain VO")
    class ToDomain {

        @Test
        @DisplayName("forpag on disk is ignored: domain always carries an empty PaymentMethodName")
        void toDomain_forpag_not_applied_to_domain_paymentMethod() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withForpag("99")
                    .build();

            CustomerPaymentMethod pm = PaymentMethodMapper.toDomain(entity.getPaymentMethod());

            assertThat(pm.paymentMethod().value())
                    .as("forpag is the Wingest code; domain name lives on a different column")
                    .isEmpty();
        }

        @Test
        @DisplayName("pripag nonzero → intervalDays.create(pripag) is present in the domain")
        void toDomain_intervalDays_present_when_pripag_nonzero() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withPripag(30)
                    .build();

            CustomerPaymentMethod pm = PaymentMethodMapper.toDomain(entity.getPaymentMethod());

            assertThat(pm.intervalDays()).isNotNull();
            assertThat(pm.intervalDays().value()).isEqualTo(30);
        }

        @Test
        @DisplayName("numpag nonzero → numberOfPayments.create(numpag) is present in the domain")
        void toDomain_numberOfPayments_present_when_numpag_nonzero() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withNumpag(2)
                    .build();

            CustomerPaymentMethod pm = PaymentMethodMapper.toDomain(entity.getPaymentMethod());

            assertThat(pm.numberOfPayments()).isNotNull();
            assertThat(pm.numberOfPayments().value()).isEqualTo(2);
        }

        @Test
        @DisplayName("pripag = 0 → intervalDays collapses to null (DDL default = no installment interval)")
        void toDomain_pripag_zero_collapses_intervalDays_to_null() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withPripag(0)
                    .build();

            CustomerPaymentMethod pm = PaymentMethodMapper.toDomain(entity.getPaymentMethod());

            assertThat(pm.intervalDays())
                    .as("pripag = 0 is the DDL 'ausente' sentinel — must collapse to null")
                    .isNull();
        }

        @Test
        @DisplayName("numpag = 0 → numberOfPayments collapses to null (DDL default = no installment count)")
        void toDomain_numpag_zero_collapses_numberOfPayments_to_null() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withNumpag(0)
                    .build();

            CustomerPaymentMethod pm = PaymentMethodMapper.toDomain(entity.getPaymentMethod());

            assertThat(pm.numberOfPayments())
                    .as("numpag = 0 is the DDL 'ausente' sentinel — must collapse to null")
                    .isNull();
        }

        @Test
        @DisplayName("pripag and numpag are independent: one nonzero, the other 0")
        void toDomain_pripag_and_numpag_are_independent() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withPripag(0)
                    .withNumpag(1)
                    .build();

            CustomerPaymentMethod pm = PaymentMethodMapper.toDomain(entity.getPaymentMethod());

            assertThat(pm.intervalDays()).isNull();
            assertThat(pm.numberOfPayments()).isNotNull();
            assertThat(pm.numberOfPayments().value()).isEqualTo(1);
        }
    }

    // --------------------------------------------------------------------
    // Tiny builder for CustomerPaymentMethod so each @Test stays focused on
    // the single field it overrides. Mirrors the IdentificationVOBuilder
    // pattern in IdentificationMapperTest.
    // --------------------------------------------------------------------

    private static PaymentMethodVOBuilder aPaymentMethod() {
        return new PaymentMethodVOBuilder();
    }

    private static final class PaymentMethodVOBuilder {
        private PaymentMethodName name = PaymentMethodName.create("Recibo 30 días");
        private PaymentDays days = PaymentDays.of(List.of(15, 30));
        private PaymentIntervalDays intervalDays = null;
        private NumberOfPayments numberOfPayments = null;

        PaymentMethodVOBuilder withPaymentMethodName(String value) {
            this.name = PaymentMethodName.create(value);
            return this;
        }

        PaymentMethodVOBuilder withPaymentDays(List<Integer> raw) {
            this.days = PaymentDays.of(raw);
            return this;
        }

        PaymentMethodVOBuilder withIntervalDays(Integer value) {
            this.intervalDays = value == null ? null : PaymentIntervalDays.create(value);
            return this;
        }

        PaymentMethodVOBuilder withNumberOfPayments(Integer value) {
            this.numberOfPayments = value == null ? null : NumberOfPayments.create(value);
            return this;
        }

        CustomerPaymentMethod build() {
            return CustomerPaymentMethod.create(name, days, intervalDays, numberOfPayments);
        }
    }
}