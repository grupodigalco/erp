package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.payment;

import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntity;
import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntityMother;
import com.digalco.erp.provider.testutil.Provider3366;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.payment.NumberOfPayments;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentIntervalDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethod;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethodName;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ProviderPaymentMethodMapper (apply path + read path + coddiv cross-orchestrator)")
class ProviderPaymentMethodMapperTest {

    private static final String FORPAG_CODE = "30";

    // ====================================================================
    // toEntity — PaymentMethod VO + PaymentMethodProjection + Currency
    //            → ProviderEntityPaymentMethod
    //
    // The mapper writes 7 columns (forpag, diapag1, diapag2, pripag, entpag,
    // numpag, coddiv) and leaves none at constructor defaults.
    // ====================================================================

    @Nested
    @DisplayName("toEntity: apply path — PaymentMethod VO + projection + currency → Wingest columns")
    class ToEntity {

        @Test
        @DisplayName("forpag is persisted verbatim from the PaymentMethodProjection (ignores VO name)")
        void toEntity_forpag_persists_projection_forpag_verbatim() {
            PaymentMethod pm = aPaymentMethod().build();

            ProviderEntity entity = new ProviderEntity();
            ProviderPaymentMethodMapper.toEntity(entity, pm, FORPAG_CODE, Currency.EUR);

            assertThat(entity.getPaymentMethod().getForpag())
                    .as("forpag must mirror the WHOLE PaymentMethodProjection.paymentMethodCode() string verbatim")
                    .isEqualTo("30");
        }

        @Test
        @DisplayName("forpag is the WHOLE projection string, not just the numeric part")
        void toEntity_forpag_persists_projection_forpag_whole_string() {
            PaymentMethod pm = aPaymentMethod().build();

            ProviderEntity entity = new ProviderEntity();
            ProviderPaymentMethodMapper.toEntity(
                    entity, pm,
                    "99",
                    Currency.EUR);

            assertThat(entity.getPaymentMethod().getForpag())
                    .isEqualTo("99");
        }

        @Test
        @DisplayName("The canonical DE provider writes forpag 'XI' with no payment days")
        void toEntity_canonical_provider_writes_forpag_XI_without_payment_days() {
            PaymentMethod pm = PaymentMethod.create(
                    PaymentMethodName.create(Provider3366.PAYMENT_METHOD_NAME),
                    PaymentDays.of(List.of()),
                    null,
                    null);

            ProviderEntity entity = new ProviderEntity();
            ProviderPaymentMethodMapper.toEntity(
                    entity, pm, Provider3366.PAYMENT_METHOD_CODE, Currency.EUR);

            assertThat(entity.getPaymentMethod().getForpag()).isEqualTo("XI");
            assertThat(entity.getPaymentMethod().getCoddiv()).isEqualTo("   ");
            assertThat(entity.getPaymentMethod().getDiapag1()).isEqualTo(0);
            assertThat(entity.getPaymentMethod().getDiapag2()).isEqualTo(0);
        }

        @Test
        @DisplayName("pripag is intervalDays.value() when intervalDays is present")
        void toEntity_pripag_is_intervalDays_value_when_present() {
            PaymentMethod pm = aPaymentMethod()
                    .withIntervalDays(30)
                    .build();

            ProviderEntity entity = new ProviderEntity();
            ProviderPaymentMethodMapper.toEntity(entity, pm, FORPAG_CODE, Currency.EUR);

            assertThat(entity.getPaymentMethod().getPripag()).isEqualTo(30);
        }

        @Test
        @DisplayName("pripag collapses to 0 when intervalDays is null (DDL absent sentinel)")
        void toEntity_pripag_collapses_to_zero_when_intervalDays_null() {
            PaymentMethod pm = aPaymentMethod()
                    .withIntervalDays(null)
                    .build();

            ProviderEntity entity = new ProviderEntity();
            ProviderPaymentMethodMapper.toEntity(entity, pm, FORPAG_CODE, Currency.EUR);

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

            ProviderEntity entity = new ProviderEntity();
            ProviderPaymentMethodMapper.toEntity(entity, pm, FORPAG_CODE, Currency.EUR);

            assertThat(entity.getPaymentMethod().getNumpag()).isEqualTo(2);
        }

        @Test
        @DisplayName("numpag collapses to 0 when numberOfPayments is null (DDL absent sentinel)")
        void toEntity_numpag_collapses_to_zero_when_numberOfPayments_null() {
            PaymentMethod pm = aPaymentMethod()
                    .withNumberOfPayments(null)
                    .build();

            ProviderEntity entity = new ProviderEntity();
            ProviderPaymentMethodMapper.toEntity(entity, pm, FORPAG_CODE, Currency.EUR);

            assertThat(entity.getPaymentMethod().getNumpag())
                    .as("null numberOfPayments must collapse to 0 — DDL 'ausente' sentinel")
                    .isEqualTo(0);
        }

        @Test
        @DisplayName("diapag1 / diapag2 are written via the shared PaymentConditionsColumnTranslator")
        void toEntity_diapag1_diapag2_persisted_via_PaymentConditionsColumnTranslator() {
            PaymentMethod pm = aPaymentMethod()
                    .withPaymentDays(List.of(5, 25))
                    .build();

            ProviderEntity entity = new ProviderEntity();
            ProviderPaymentMethodMapper.toEntity(entity, pm, FORPAG_CODE, Currency.EUR);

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

            ProviderEntity entity = new ProviderEntity();
            ProviderPaymentMethodMapper.toEntity(entity, pm, FORPAG_CODE, Currency.EUR);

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
            ProviderEntity entity = new ProviderEntity();

            ProviderPaymentMethodMapper.toEntity(entity, pm, FORPAG_CODE, Currency.EUR);

            assertThat(entity.getPaymentMethod().getCoddiv())
                    .as("EUR must map to the DDL empty-sentinel '   ' on the apply path")
                    .isEqualTo(EMPTY_SENTINEL);
        }

        @Test
        @DisplayName("Currency.USD → coddiv '002'")
        void toEntity_coddiv_maps_USD_to_002() {
            PaymentMethod pm = aPaymentMethod().build();
            ProviderEntity entity = new ProviderEntity();

            ProviderPaymentMethodMapper.toEntity(entity, pm, FORPAG_CODE, Currency.USD);

            assertThat(entity.getPaymentMethod().getCoddiv())
                    .as("USD must map to Wingest code '002' on the apply path")
                    .isEqualTo(USD_CODE);
        }

        @Test
        @DisplayName("Currency.GBP → coddiv '003'")
        void toEntity_coddiv_maps_GBP_to_003() {
            PaymentMethod pm = aPaymentMethod().build();
            ProviderEntity entity = new ProviderEntity();

            ProviderPaymentMethodMapper.toEntity(entity, pm, FORPAG_CODE, Currency.GBP);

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

            ProviderEntity entity = new ProviderEntity();
            ProviderPaymentMethodMapper.toEntity(entity, pm, FORPAG_CODE, Currency.EUR);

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

            ProviderEntity entity = new ProviderEntity();
            ProviderPaymentMethodMapper.toEntity(entity, pm, FORPAG_CODE, Currency.EUR);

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

            ProviderEntity entity = new ProviderEntity();
            ProviderPaymentMethodMapper.toEntity(entity, pm, FORPAG_CODE, Currency.EUR);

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

            ProviderEntity entity = new ProviderEntity();
            ProviderPaymentMethodMapper.toEntity(entity, pm, FORPAG_CODE, Currency.EUR);

            assertThat(entity.getPaymentMethod().getEntpag())
                    .as("null numberOfPayments must collapse entpag to zero regardless of intervalDays")
                    .isEqualTo(0);
        }
    }

    // ====================================================================
    // toDomain — read path: ProviderEntityPaymentMethod → PaymentMethod
    //
    // The mapper does NOT cross to PaymentMethod from coddiv — coddiv
    // crosses at the orchestrator (ProviderEntityMapper.toDomain). This
    // is the SRP discipline mirrored from the customer mapper.
    // ====================================================================

    @Nested
    @DisplayName("toDomain: read path — Wingest payment method columns → PaymentMethod VO")
    class ToDomain {

        @Test
        @DisplayName("no name supplied → domain carries a null PaymentMethodName (absence)")
        void toDomain_without_supplied_name_keeps_null_paymentMethodName() {
            ProviderEntity entity = new ProviderEntity();
            entity.getPaymentMethod().setForpag("99");

            PaymentMethod pm = ProviderPaymentMethodMapper.toDomain(entity.getPaymentMethod(), null);

            assertThat(pm.paymentMethod())
                    .as("forpag is the Wingest code and no ERP name was supplied — absence is null, never an empty value object")
                    .isNull();
        }

        @Test
        @DisplayName("pripag nonzero → intervalDays.create(pripag) is present in the domain")
        void toDomain_intervalDays_present_when_pripag_nonzero() {
            ProviderEntity entity = new ProviderEntity();
            entity.getPaymentMethod().setPripag(30);

            PaymentMethod pm = ProviderPaymentMethodMapper.toDomain(entity.getPaymentMethod(), null);

            assertThat(pm.intervalDays()).isNotNull();
            assertThat(pm.intervalDays().value()).isEqualTo(30);
        }

        @Test
        @DisplayName("numpag nonzero → numberOfPayments.create(numpag) is present in the domain")
        void toDomain_numberOfPayments_present_when_numpag_nonzero() {
            ProviderEntity entity = new ProviderEntity();
            entity.getPaymentMethod().setNumpag(2);

            PaymentMethod pm = ProviderPaymentMethodMapper.toDomain(entity.getPaymentMethod(), null);

            assertThat(pm.numberOfPayments()).isNotNull();
            assertThat(pm.numberOfPayments().value()).isEqualTo(2);
        }

        @Test
        @DisplayName("pripag = 0 → intervalDays collapses to null (DDL default = no installment interval)")
        void toDomain_pripag_zero_collapses_intervalDays_to_null() {
            ProviderEntity entity = new ProviderEntity();
            entity.getPaymentMethod().setPripag(0);

            PaymentMethod pm = ProviderPaymentMethodMapper.toDomain(entity.getPaymentMethod(), null);

            assertThat(pm.intervalDays())
                    .as("pripag = 0 is the DDL 'ausente' sentinel — must collapse to null")
                    .isNull();
        }

        @Test
        @DisplayName("numpag = 0 → numberOfPayments collapses to null (DDL default = no installment count)")
        void toDomain_numpag_zero_collapses_numberOfPayments_to_null() {
            ProviderEntity entity = new ProviderEntity();
            entity.getPaymentMethod().setNumpag(0);

            PaymentMethod pm = ProviderPaymentMethodMapper.toDomain(entity.getPaymentMethod(), null);

            assertThat(pm.numberOfPayments())
                    .as("numpag = 0 is the DDL 'ausente' sentinel — must collapse to null")
                    .isNull();
        }

        @Test
        @DisplayName("pripag and numpag are independent: one nonzero, the other 0")
        void toDomain_pripag_and_numpag_are_independent() {
            ProviderEntity entity = new ProviderEntity();
            entity.getPaymentMethod().setPripag(0);
            entity.getPaymentMethod().setNumpag(1);

            PaymentMethod pm = ProviderPaymentMethodMapper.toDomain(entity.getPaymentMethod(), null);

            assertThat(pm.intervalDays()).isNull();
            assertThat(pm.numberOfPayments()).isNotNull();
            assertThat(pm.numberOfPayments().value()).isEqualTo(1);
        }

        @Test
        @DisplayName("an absent pripag column leaves the interval absent")
        void toDomain_absent_pripag_leaves_the_interval_absent() {
            ProviderEntity entity = new ProviderEntity();
            entity.getPaymentMethod().setPripag(null);

            PaymentMethod pm = ProviderPaymentMethodMapper.toDomain(entity.getPaymentMethod(), null);

            assertThat(pm.intervalDays())
                    .as("a null pripag is 'not informed' — the domain carries the absence")
                    .isNull();
        }

        @Test
        @DisplayName("a negative pripag column rehydrates the interval without throwing")
        void toDomain_negative_pripag_rehydrates_the_interval_without_throwing() {
            ProviderEntity entity = new ProviderEntity();
            entity.getPaymentMethod().setPripag(-5);

            PaymentMethod pm = ProviderPaymentMethodMapper.toDomain(entity.getPaymentMethod(), null);

            assertThat(pm.intervalDays()).isNotNull();
            assertThat(pm.intervalDays().value())
                    .as("a legacy row with a negative interval is rehydrated verbatim — the read never throws")
                    .isEqualTo(-5);
        }

        @Test
        @DisplayName("a negative numpag column rehydrates the number of payments without throwing")
        void toDomain_negative_numpag_rehydrates_the_number_of_payments_without_throwing() {
            ProviderEntity entity = new ProviderEntity();
            entity.getPaymentMethod().setNumpag(-5);

            PaymentMethod pm = ProviderPaymentMethodMapper.toDomain(entity.getPaymentMethod(), null);

            assertThat(pm.numberOfPayments()).isNotNull();
            assertThat(pm.numberOfPayments().value())
                    .as("a legacy row with a negative number of payments is rehydrated verbatim — the read never throws")
                    .isEqualTo(-5);
        }

        @Test
        @DisplayName("diapag1 nonzero and diapag2 zero → single-day PaymentDays from diapag1")
        void toDomain_diapag1_nonzero_diapag2_zero_collapses_to_single_day() {
            ProviderEntity entity = new ProviderEntity();
            entity.getPaymentMethod().setDiapag1(15);
            entity.getPaymentMethod().setDiapag2(0);

            PaymentMethod pm = ProviderPaymentMethodMapper.toDomain(entity.getPaymentMethod(), null);

            assertThat(pm.paymentDays()).isNotNull();
            assertThat(pm.paymentDays().values())
                    .extracting(d -> d.value())
                    .containsExactly(15);
        }

        @Test
        @DisplayName("diapag1 nonzero and diapag2 nonzero → two-day PaymentDays")
        void toDomain_both_diapags_nonzero_collapses_to_two_days() {
            ProviderEntity entity = new ProviderEntity();
            entity.getPaymentMethod().setDiapag1(5);
            entity.getPaymentMethod().setDiapag2(25);

            PaymentMethod pm = ProviderPaymentMethodMapper.toDomain(entity.getPaymentMethod(), null);

            assertThat(pm.paymentDays().values())
                    .extracting(d -> d.value())
                    .containsExactly(5, 25);
        }

        @Test
        @DisplayName("diapag1=0 and diapag2=0 → null PaymentDays (DDL absent sentinel)")
        void toDomain_both_diapags_zero_collapses_to_null_paymentDays() {
            ProviderEntity entity = new ProviderEntity();
            entity.getPaymentMethod().setDiapag1(0);
            entity.getPaymentMethod().setDiapag2(0);

            PaymentMethod pm = ProviderPaymentMethodMapper.toDomain(entity.getPaymentMethod(), null);

            assertThat(pm.paymentDays())
                    .as("diapag1=0 and diapag2=0 is the DDL 'ausente' sentinel — must collapse to null")
                    .isNull();
        }
    }

    @Nested
    @DisplayName("toDomain: read path with the ERP payment-method name supplied")
    class ToDomainWithName {

        @Test
        @DisplayName("supplied name → domain carries a PaymentMethodName with that value verbatim (not trimmed)")
        void toDomain_with_supplied_name_materialises_the_name_verbatim() {
            ProviderEntity entity = ProviderEntityMother.aValidProvider()
                    .withForpag("99")
                    .build();

            PaymentMethod pm = ProviderPaymentMethodMapper.toDomain(
                    entity.getPaymentMethod(), "  Recibo 30 días  ");

            assertThat(pm.paymentMethod())
                    .as("the ERP 'des' is a varchar stored verbatim — the mapper must not trim it")
                    .isNotNull();
            assertThat(pm.paymentMethod().value())
                    .isEqualTo("  Recibo 30 días  ");
        }

        @Test
        @DisplayName("null name → domain carries a null PaymentMethodName (absence)")
        void toDomain_with_null_name_keeps_the_name_absent() {
            ProviderEntity entity = ProviderEntityMother.aValidProvider()
                    .withForpag("99")
                    .build();

            PaymentMethod pm = ProviderPaymentMethodMapper.toDomain(entity.getPaymentMethod(), null);

            assertThat(pm.paymentMethod())
                    .as("absence is null — never a value object holding an empty string")
                    .isNull();
        }

        @Test
        @DisplayName("blank name → domain carries a null PaymentMethodName (absence)")
        void toDomain_with_blank_name_keeps_the_name_absent() {
            ProviderEntity entity = ProviderEntityMother.aValidProvider()
                    .withForpag("99")
                    .build();

            PaymentMethod pm = ProviderPaymentMethodMapper.toDomain(entity.getPaymentMethod(), "   ");

            assertThat(pm.paymentMethod())
                    .as("a blank ERP name is absence — never a value object holding blanks")
                    .isNull();
        }
    }

    // --------------------------------------------------------------------
    // Builder for PaymentMethod so each @Test stays focused on the single
    // field it overrides. Mirrors the IdentificationVOBuilder pattern in
    // IdentificationMapperTest.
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
