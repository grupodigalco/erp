package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.payment;

import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethod;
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
            PaymentMethod pm = aPaymentMethod()
                    .withPaymentMethodName("Recibo 30 días")
                    .build();

            CustomerEntity entity = new CustomerEntity();
            PaymentMethodMapper.toEntity(entity, pm, Currency.EUR, "99");

            assertThat(entity.getPaymentMethod().getForpag())
                    .as("forpag must mirror the WHOLE forpagCode string parameter verbatim")
                    .isEqualTo("99");
        }

        @Test
        @DisplayName("pripag is intervalDays.value() when intervalDays is present")
        void toEntity_pripag_is_intervalDays_value_when_present() {
            PaymentMethod pm = aPaymentMethod()
                    .withIntervalDays(30)
                    .build();

            CustomerEntity entity = new CustomerEntity();
            PaymentMethodMapper.toEntity(entity, pm, Currency.EUR, FORPAG);

            assertThat(entity.getPaymentMethod().getPripag()).isEqualTo(30);
        }

        @Test
        @DisplayName("pripag collapses to 0 when intervalDays is null (DDL default sentinel)")
        void toEntity_pripag_collapses_to_zero_when_intervalDays_null() {
            PaymentMethod pm = aPaymentMethod()
                    .withIntervalDays(null)
                    .build();

            CustomerEntity entity = new CustomerEntity();
            PaymentMethodMapper.toEntity(entity, pm, Currency.EUR, FORPAG);

            assertThat(entity.getPaymentMethod().getPripag())
                    .as("null intervalDays must collapse to 0 — DDL 'ausente' sentinel")
                    .isEqualTo(0);
        }

        @Test
        @DisplayName("numpag is numberOfPayments.value() when numberOfPayments is present")
        void toEntity_numpag_is_numberOfPayments_value_when_present() {
            PaymentMethod pm = aPaymentMethod()
                    .withNumberOfPayments(2)
                    .build();

            CustomerEntity entity = new CustomerEntity();
            PaymentMethodMapper.toEntity(entity, pm, Currency.EUR, FORPAG);

            assertThat(entity.getPaymentMethod().getNumpag()).isEqualTo(2);
        }

        @Test
        @DisplayName("numpag collapses to 0 when numberOfPayments is null (DDL default sentinel)")
        void toEntity_numpag_collapses_to_zero_when_numberOfPayments_null() {
            PaymentMethod pm = aPaymentMethod()
                    .withNumberOfPayments(null)
                    .build();

            CustomerEntity entity = new CustomerEntity();
            PaymentMethodMapper.toEntity(entity, pm, Currency.EUR, FORPAG);

            assertThat(entity.getPaymentMethod().getNumpag())
                    .as("null numberOfPayments must collapse to 0 — DDL 'ausente' sentinel")
                    .isEqualTo(0);
        }

        @Test
        @DisplayName("diapag1 / diapag2 are written via the shared PaymentConditionsColumnTranslator (seam)")
        void toEntity_diapag1_diapag2_persisted_via_PaymentConditionsColumnTranslator() {
            PaymentMethod pm = aPaymentMethod()
                    .withPaymentDays(List.of(5, 25))
                    .build();

            CustomerEntity entity = new CustomerEntity();
            PaymentMethodMapper.toEntity(entity, pm, Currency.EUR, FORPAG);

            assertThat(entity.getPaymentMethod().getDiapag1()).isEqualTo(5);
            assertThat(entity.getPaymentMethod().getDiapag2()).isEqualTo(25);
        }

        @Test
        @DisplayName("pripag and numpag are independent: one present, the other null")
        void toEntity_pripag_and_numpag_are_independent() {
            PaymentMethod pm = aPaymentMethod()
                    .withIntervalDays(30)
                    .withNumberOfPayments(null)
                    .build();

            CustomerEntity entity = new CustomerEntity();
            PaymentMethodMapper.toEntity(entity, pm, Currency.EUR, FORPAG);

            assertThat(entity.getPaymentMethod().getPripag()).isEqualTo(30);
            assertThat(entity.getPaymentMethod().getNumpag()).isEqualTo(0);
        }
    }

    @Nested
    @DisplayName("toEntity: coddiv ← Currency (delegated to CurrencyColumnCodes)")
    class ToEntityCoddiv {

        private static final String EMPTY_SENTINEL = "   ";
        private static final String USD_CODE = "002";
        private static final String GBP_CODE = "003";

        @Test
        @DisplayName("Currency.EUR → coddiv '   ' (base-currency empty-sentinel)")
        void toEntity_coddiv_maps_EUR_to_three_spaces() {
            PaymentMethod pm = aPaymentMethod().build();
            CustomerEntity entity = new CustomerEntity();

            PaymentMethodMapper.toEntity(entity, pm, Currency.EUR, FORPAG);

            assertThat(entity.getPaymentMethod().getCoddiv())
                    .as("EUR must map to the DDL empty-sentinel '   ' on the apply path")
                    .isEqualTo(EMPTY_SENTINEL);
        }

        @Test
        @DisplayName("Currency.USD → coddiv '002'")
        void toEntity_coddiv_maps_USD_to_002() {
            PaymentMethod pm = aPaymentMethod().build();
            CustomerEntity entity = new CustomerEntity();

            PaymentMethodMapper.toEntity(entity, pm, Currency.USD, FORPAG);

            assertThat(entity.getPaymentMethod().getCoddiv())
                    .as("USD must map to Wingest code '002' on the apply path")
                    .isEqualTo(USD_CODE);
        }

        @Test
        @DisplayName("Currency.GBP → coddiv '003'")
        void toEntity_coddiv_maps_GBP_to_003() {
            PaymentMethod pm = aPaymentMethod().build();
            CustomerEntity entity = new CustomerEntity();

            PaymentMethodMapper.toEntity(entity, pm, Currency.GBP, FORPAG);

            assertThat(entity.getPaymentMethod().getCoddiv())
                    .as("GBP must map to Wingest code '003' on the apply path")
                    .isEqualTo(GBP_CODE);
        }
    }

    @Nested
    @DisplayName("toEntity: entpag ← numberOfPayments + intervalDays (installment interval gate)")
    class ToEntityEntpag {

        @Test
        @DisplayName("numberOfPayments=2 + intervalDays=30 → entpag=30 (intervalDays.value() takes over)")
        void toEntity_entpag_is_intervalDays_value_when_numberOfPayments_above_one() {
            PaymentMethod pm = aPaymentMethod()
                    .withNumberOfPayments(2)
                    .withIntervalDays(30)
                    .build();

            CustomerEntity entity = new CustomerEntity();
            PaymentMethodMapper.toEntity(entity, pm, Currency.EUR, FORPAG);

            assertThat(entity.getPaymentMethod().getEntpag())
                    .as("numberOfPayments > 1 with intervalDays present → entpag mirrors intervalDays.value()")
                    .isEqualTo(30);
        }

        @Test
        @DisplayName("numberOfPayments=1 + intervalDays=30 → entpag=0 (single payment, no interval applied)")
        void toEntity_entpag_collapses_when_numberOfPayments_equals_one() {
            PaymentMethod pm = aPaymentMethod()
                    .withNumberOfPayments(1)
                    .withIntervalDays(30)
                    .build();

            CustomerEntity entity = new CustomerEntity();
            PaymentMethodMapper.toEntity(entity, pm, Currency.EUR, FORPAG);

            assertThat(entity.getPaymentMethod().getEntpag())
                    .as("numberOfPayments <= 1 must collapse entpag to zero regardless of intervalDays")
                    .isEqualTo(0);
        }

        @Test
        @DisplayName("numberOfPayments=2 + intervalDays=null → entpag=0 (intervalDays missing is the safe default)")
        void toEntity_entpag_collapses_when_intervalDays_null_and_numberOfPayments_above_one() {
            PaymentMethod pm = aPaymentMethod()
                    .withNumberOfPayments(2)
                    .withIntervalDays(null)
                    .build();

            CustomerEntity entity = new CustomerEntity();
            PaymentMethodMapper.toEntity(entity, pm, Currency.EUR, FORPAG);

            assertThat(entity.getPaymentMethod().getEntpag())
                    .as("numberOfPayments > 1 with intervalDays null → entpag collapses to zero")
                    .isEqualTo(0);
        }

        @Test
        @DisplayName("numberOfPayments=null → entpag=0 (no schedule → no interval written)")
        void toEntity_entpag_collapses_when_numberOfPayments_null() {
            PaymentMethod pm = aPaymentMethod()
                    .withNumberOfPayments(null)
                    .withIntervalDays(30)
                    .build();

            CustomerEntity entity = new CustomerEntity();
            PaymentMethodMapper.toEntity(entity, pm, Currency.EUR, FORPAG);

            assertThat(entity.getPaymentMethod().getEntpag())
                    .as("null numberOfPayments must collapse entpag to zero regardless of intervalDays")
                    .isEqualTo(0);
        }
    }

    @Nested
    @DisplayName("toEntity: nopagini1 / nopagfin1 stay at constructor default \"\" (mapper does not touch them)")
    class ToEntityNopagini1Nopagfin1 {

        @Test
        @DisplayName("after toEntity, getNopagini1() and getNopagfin1() remain on the constructor default ''")
        void toEntity_nopagini1_and_nopagfin1_stay_at_default() {
            PaymentMethod pm = aPaymentMethod()
                    .withNumberOfPayments(2)
                    .withIntervalDays(30)
                    .build();

            CustomerEntity entity = new CustomerEntity();
            PaymentMethodMapper.toEntity(entity, pm, Currency.EUR, FORPAG);

            assertThat(entity.getPaymentMethod().getNopagini1())
                    .as("nopagini1 is not mapped from the domain — stays at constructor default ''")
                    .isEqualTo("");
            assertThat(entity.getPaymentMethod().getNopagfin1())
                    .as("nopagfin1 is not mapped from the domain — stays at constructor default ''")
                    .isEqualTo("");
        }
    }

    @Nested
    @DisplayName("toDomain: read path — Wingest columns → domain VO")
    class ToDomain {

        @Test
        @DisplayName("no name supplied → domain carries a null PaymentMethodName (absence)")
        void toDomain_without_supplied_name_keeps_null_paymentMethodName() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withForpag("99")
                    .build();

            PaymentMethod pm = PaymentMethodMapper.toDomain(entity.getPaymentMethod(), null);

            assertThat(pm.paymentMethod())
                    .as("forpag is the Wingest code and no ERP name was supplied — absence is null, never an empty value object")
                    .isNull();
        }

        @Test
        @DisplayName("pripag nonzero → intervalDays.create(pripag) is present in the domain")
        void toDomain_intervalDays_present_when_pripag_nonzero() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withPripag(30)
                    .build();

            PaymentMethod pm = PaymentMethodMapper.toDomain(entity.getPaymentMethod(), null);

            assertThat(pm.intervalDays()).isNotNull();
            assertThat(pm.intervalDays().value()).isEqualTo(30);
        }

        @Test
        @DisplayName("numpag nonzero → numberOfPayments.create(numpag) is present in the domain")
        void toDomain_numberOfPayments_present_when_numpag_nonzero() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withNumpag(2)
                    .build();

            PaymentMethod pm = PaymentMethodMapper.toDomain(entity.getPaymentMethod(), null);

            assertThat(pm.numberOfPayments()).isNotNull();
            assertThat(pm.numberOfPayments().value()).isEqualTo(2);
        }

        @Test
        @DisplayName("pripag = 0 → intervalDays collapses to null (DDL default = no installment interval)")
        void toDomain_pripag_zero_collapses_intervalDays_to_null() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withPripag(0)
                    .build();

            PaymentMethod pm = PaymentMethodMapper.toDomain(entity.getPaymentMethod(), null);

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

            PaymentMethod pm = PaymentMethodMapper.toDomain(entity.getPaymentMethod(), null);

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

            PaymentMethod pm = PaymentMethodMapper.toDomain(entity.getPaymentMethod(), null);

            assertThat(pm.intervalDays()).isNull();
            assertThat(pm.numberOfPayments()).isNotNull();
            assertThat(pm.numberOfPayments().value()).isEqualTo(1);
        }
        @Test
        @DisplayName("an absent pripag column leaves the interval absent")
        void toDomain_absent_pripag_leaves_the_interval_absent() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer().build();
            entity.getPaymentMethod().setPripag(null);

            PaymentMethod pm = PaymentMethodMapper.toDomain(entity.getPaymentMethod(), null);

            assertThat(pm.intervalDays())
                    .as("a null pripag is 'not informed' — the domain carries the absence")
                    .isNull();
        }

        @Test
        @DisplayName("a negative pripag column rehydrates the interval without throwing")
        void toDomain_negative_pripag_rehydrates_the_interval_without_throwing() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withPripag(-5)
                    .build();

            PaymentMethod pm = PaymentMethodMapper.toDomain(entity.getPaymentMethod(), null);

            assertThat(pm.intervalDays()).isNotNull();
            assertThat(pm.intervalDays().value())
                    .as("a legacy row with a negative interval is rehydrated verbatim — the read never throws")
                    .isEqualTo(-5);
        }

        @Test
        @DisplayName("a negative numpag column rehydrates the number of payments without throwing")
        void toDomain_negative_numpag_rehydrates_the_number_of_payments_without_throwing() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withNumpag(-5)
                    .build();

            PaymentMethod pm = PaymentMethodMapper.toDomain(entity.getPaymentMethod(), null);

            assertThat(pm.numberOfPayments()).isNotNull();
            assertThat(pm.numberOfPayments().value())
                    .as("a legacy row with a negative number of payments is rehydrated verbatim — the read never throws")
                    .isEqualTo(-5);
        }
    }

    @Nested
    @DisplayName("toDomain: read path with the ERP payment-method name supplied")
    class ToDomainWithName {

        @Test
        @DisplayName("supplied name → domain carries a PaymentMethodName with that value verbatim (not trimmed)")
        void toDomain_with_supplied_name_materialises_the_name_verbatim() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withForpag("99")
                    .build();

            PaymentMethod pm = PaymentMethodMapper.toDomain(entity.getPaymentMethod(), "  Recibo 30 días  ");

            assertThat(pm.paymentMethod())
                    .as("the ERP 'des' is a varchar stored verbatim — the mapper must not trim it")
                    .isNotNull();
            assertThat(pm.paymentMethod().value())
                    .isEqualTo("  Recibo 30 días  ");
        }

        @Test
        @DisplayName("null name → domain carries a null PaymentMethodName (absence)")
        void toDomain_with_null_name_keeps_the_name_absent() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withForpag("99")
                    .build();

            PaymentMethod pm = PaymentMethodMapper.toDomain(entity.getPaymentMethod(), null);

            assertThat(pm.paymentMethod())
                    .as("absence is null — never a value object holding an empty string")
                    .isNull();
        }

        @Test
        @DisplayName("blank name → domain carries a null PaymentMethodName (absence)")
        void toDomain_with_blank_name_keeps_the_name_absent() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withForpag("99")
                    .build();

            PaymentMethod pm = PaymentMethodMapper.toDomain(entity.getPaymentMethod(), "   ");

            assertThat(pm.paymentMethod())
                    .as("a blank ERP name is absence — never a value object holding blanks")
                    .isNull();
        }
    }

    // --------------------------------------------------------------------
    // Tiny builder for PaymentMethod so each @Test stays focused on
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

        PaymentMethod build() {
            return PaymentMethod.create(name, days, intervalDays, numberOfPayments);
        }
    }
}