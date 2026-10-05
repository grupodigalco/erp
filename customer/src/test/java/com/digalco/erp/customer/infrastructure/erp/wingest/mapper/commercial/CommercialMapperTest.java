package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.commercial;

import com.digalco.erp.customer.domain.valueobjects.Activity;
import com.digalco.erp.customer.domain.valueobjects.CreditRisk;
import com.digalco.erp.customer.domain.valueobjects.CustomerCommercial;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.customer.domain.valueobjects.CustomerTypeName;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntityCommercial;
import com.digalco.erp.shared.domain.valueobjects.name.AgentName;
import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.name.LegalName;
import com.digalco.erp.shared.domain.valueobjects.person.PersonType;
import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import com.digalco.erp.shared.domain.valueobjects.identity.VatNumber;
import com.digalco.erp.shared.domain.valueobjects.tax.WithholdingRate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("CommercialMapper (toEntity routing + toDomain hardcoded defaults)")
class CommercialMapperTest {

    // ====================================================================
    // toEntity — ruteo a los 4 sub-helpers (tipfac, tippor, codrep, tipcli)
    // más los dos campos derivados de creditRisk (riecon + conrie).
    // Cada test fija un solo ruteo para mantener la aserción legible.
    // ====================================================================

    @Nested
    @DisplayName("toEntity: ruteo por sub-helper")
    class ToEntityRouting {

        @Test
        @DisplayName("billingType DEPOSIT30 → tipfac 'D3' (ruteo a BillingTypeColumnTranslator)")
        void toEntity_routes_tipfac_through_BillingTypeColumnTranslator() {
            CustomerEntity entity = applyToEntity(
                    commercial(BillingType.DEPOSIT30, "Recogerán"),
                    identification(VatRegime.of("R1"), false));

            assertThat(entity.getCommercial().getTipfac())
                    .isEqualTo("D3");
        }

        @Test
        @DisplayName("creditRisk.amount() → riecon; conrie = (signum > 0)")
        void toEntity_routes_riecon_and_conrie_from_creditRisk() {
            CustomerEntity entityWithPositive = applyToEntity(
                    commercialWithCreditRisk(new BigDecimal("1500.00")),
                    identification(VatRegime.of("R1"), false));
            assertThat(entityWithPositive.getCommercial().getRiecon())
                    .isEqualByComparingTo(new BigDecimal("1500.00"));
            assertThat(entityWithPositive.getCommercial().isConrie())
                    .as("conrie = (amount > 0) — a positive credit risk must flip the flag on")
                    .isTrue();

            CustomerEntity entityWithZero = applyToEntity(
                    commercialWithCreditRisk(BigDecimal.ZERO),
                    identification(VatRegime.of("R1"), false));
            assertThat(entityWithZero.getCommercial().getRiecon())
                    .isEqualByComparingTo(BigDecimal.ZERO);
            assertThat(entityWithZero.getCommercial().isConrie())
                    .as("conrie = (amount > 0) — a zero credit risk must keep the flag off")
                    .isFalse();
        }

        @Test
        @DisplayName("shippingService 'Recogerán' → tippor 'Recogerán' (override sobre transportType)")
        void toEntity_routes_tippor_through_TipporColumnResolver() {
            CustomerEntity entity = applyToEntity(
                    commercial(BillingType.MONTHLY, "Recogerán"),
                    identification(VatRegime.of("R1"), false));

            assertThat(entity.getCommercial().getTippor())
                    .as("The override must route through TipporColumnResolver verbatim")
                    .isEqualTo("Recogerán");
        }

        @Test
        @DisplayName("agent 'DIGALCO' → codrep 102 (ruteo a AgentColumnTranslator, case-insensitive)")
        void toEntity_routes_codrep_through_AgentColumnTranslator() {
            CustomerEntity entity = applyToEntity(
                    commercialWithAgent("DIGALCO", BillingType.MONTHLY, "Servicio Normal"),
                    identification(VatRegime.of("R1"), false));

            assertThat(entity.getCommercial().getCodrep())
                    .as("DIGALCO (uppercase) must route to codrep 102 — AgentColumnTranslator is case-insensitive")
                    .isEqualTo(102);
        }

        @Test
        @DisplayName("Distribución + R1 + taxInvestment → tipcli 'DIS2' (ruteo a TipcliColumnResolver)")
        void toEntity_routes_tipcli_through_TipcliColumnResolver() {
            CustomerEntity entity = applyToEntity(
                    commercialWithCustomerType("Distribución", BillingType.MONTHLY, "Servicio Normal"),
                    identification(VatRegime.of("R1"), true));

            assertThat(entity.getCommercial().getTipcli())
                    .as("Distribución + R1 + taxInvestment must route to 'DIS2' through TipcliColumnResolver")
                    .isEqualTo("DIS2");
        }
    }

    // ====================================================================
    // toDomain — CERO cobertura directa antes de este test.
    // El método hardcodea 5 placeholders (billingType/customerType/agent/
    // transportType/currency) y re-construye creditRisk + shippingService
    // desde las columnas persistidas. Estos tests pinean cada uno para
    // detectar "mejoras silenciosas" del read path.
    // ====================================================================

    @Nested
    @DisplayName("toDomain: placeholders hardcoded (red de seguridad)")
    class ToDomainHardcodedDefaults {

        @Test
        @DisplayName("billingType siempre es MONTHLY (placeholder — no se lee de la entidad)")
        void toDomain_billingType_is_hardcoded_to_MONTHLY() {
            CustomerEntity entity = entityWithCommercial(tipfac -> {}, BigDecimal.ZERO, "Portes Pagados");

            CustomerCommercial domain = CommercialMapper.toDomain(entity.getCommercial());

            assertThat(domain.billingType())
                    .as("toDomain must NOT derive billingType from tipfac — it is the read-path placeholder, pinned to MONTHLY")
                    .isEqualTo(BillingType.MONTHLY);
        }

        @Test
        @DisplayName("customerType es siempre string vacío (placeholder)")
        void toDomain_customerType_is_hardcoded_to_empty_string() {
            CustomerEntity entity = new CustomerEntity();

            CustomerCommercial domain = CommercialMapper.toDomain(entity.getCommercial());

            assertThat(domain.customerType().value())
                    .as("customerType is the read-path placeholder — collapsed to empty string")
                    .isEqualTo("");
        }

        @Test
        @DisplayName("agent es siempre string vacío (placeholder)")
        void toDomain_agent_is_hardcoded_to_empty_string() {
            CustomerEntity entity = new CustomerEntity();

            CustomerCommercial domain = CommercialMapper.toDomain(entity.getCommercial());

            assertThat(domain.agent().value())
                    .as("agent is the read-path placeholder — collapsed to empty string (no codrep → name inverse)")
                    .isEqualTo("");
        }

        @Test
        @DisplayName("transportType es siempre PAID (placeholder — no se deriva de tippor)")
        void toDomain_transportType_is_hardcoded_to_PAID() {
            CustomerEntity entity = entityWithCommercial(
                    tipfac -> tipfac.setTippor("Recogerán"),
                    BigDecimal.ZERO,
                    "Recogerán");

            CustomerCommercial domain = CommercialMapper.toDomain(entity.getCommercial());

            assertThat(domain.transportType())
                    .as("toDomain must NOT derive transportType from tippor — pinned to PAID regardless of column content")
                    .isEqualTo(TransportType.PAID);
        }

        @Test
        @DisplayName("currency es siempre null (placeholder — el bridge no persiste currency en commercial)")
        void toDomain_currency_is_hardcoded_to_null() {
            CustomerEntity entity = new CustomerEntity();

            CustomerCommercial domain = CommercialMapper.toDomain(entity.getCommercial());

            assertThat(domain.currency())
                    .as("currency is the read-path placeholder — pinned to null (lives in othersFields.coddiv, not commercial)")
                    .isNull();
        }

        @Test
        @DisplayName("riecon persistido → creditRisk(amount) usando bypass canonical")
        void toDomain_creditRisk_wraps_riecon_with_new_CreditRisk() {
            CustomerEntity entity = entityWithCommercial(
                    c -> {},
                    new BigDecimal("2500.00"),
                    "Portes Pagados");

            CustomerCommercial domain = CommercialMapper.toDomain(entity.getCommercial());

            assertThat(domain.creditRisk())
                    .as("A non-null riecon must wrap into a CreditRisk VO via the read-path bypass canonical (ADR-007)")
                    .isNotNull();
            assertThat(domain.creditRisk().amount())
                    .isEqualByComparingTo(new BigDecimal("2500.00"));
        }

        @Test
        @DisplayName("riecon null → creditRisk null (defensivo, sin NPE)")
        void toDomain_creditRisk_is_null_when_riecon_is_null() {
            CustomerEntity entity = new CustomerEntity();
            entity.getCommercial().setRiecon(null);

            CustomerCommercial domain = CommercialMapper.toDomain(entity.getCommercial());

            assertThat(domain.creditRisk())
                    .as("A null riecon must collapse to a null CreditRisk — no NPE on the read path")
                    .isNull();
        }

        @Test
        @DisplayName("shippingService envuelve tippor a través de MappingUtils.nz (null → '' , valor → verbatim)")
        void toDomain_shippingService_maps_tippor_through_MappingUtils_nz() {
            CustomerEntity entityWithValue = new CustomerEntity();
            entityWithValue.getCommercial().setTippor("Recogerán");
            assertThat(CommercialMapper.toDomain(entityWithValue.getCommercial()).shippingService().value())
                    .as("Non-null tippor must land on shippingService verbatim")
                    .isEqualTo("Recogerán");

            CustomerEntity entityWithNull = new CustomerEntity();
            entityWithNull.getCommercial().setTippor(null);
            assertThat(CommercialMapper.toDomain(entityWithNull.getCommercial()).shippingService().value())
                    .as("null tippor must collapse to '' via MappingUtils.nz — the ShippingServiceName VO accepts the empty string")
                    .isEqualTo("");
        }
    }

    // --------------------------------------------------------------------
    // Builders
    // --------------------------------------------------------------------

    private static CustomerEntity applyToEntity(
            CustomerCommercial commercial,
            CustomerIdentification identification) {
        CustomerEntity entity = new CustomerEntity();
        CommercialMapper.toEntity(entity, commercial, identification);
        return entity;
    }

    private static CustomerCommercial commercial(
            BillingType billingType, String shippingServiceValue) {
        return commercialWithAgent("Zoca", billingType, shippingServiceValue);
    }

    private static CustomerCommercial commercialWithAgent(
            String agentName, BillingType billingType, String shippingServiceValue) {
        return new CustomerCommercial(
                billingType,
                CreditRisk.of(new BigDecimal("1500.00")),
                CustomerTypeName.create("Cliente Final"),
                AgentName.create(agentName),
                TransportType.PAID,
                ShippingServiceName.create(shippingServiceValue),
                null);
    }

    private static CustomerCommercial commercialWithCustomerType(
            String customerTypeValue, BillingType billingType, String shippingServiceValue) {
        return new CustomerCommercial(
                billingType,
                CreditRisk.of(new BigDecimal("1500.00")),
                CustomerTypeName.create(customerTypeValue),
                AgentName.create("Zoca"),
                TransportType.PAID,
                ShippingServiceName.create(shippingServiceValue),
                null);
    }

    private static CustomerCommercial commercialWithCreditRisk(
            BigDecimal creditRiskAmount) {
        return new CustomerCommercial(
                BillingType.MONTHLY,
                CreditRisk.of(creditRiskAmount),
                CustomerTypeName.create("Cliente Final"),
                AgentName.create("Zoca"),
                TransportType.PAID,
                ShippingServiceName.create("Servicio Normal"),
                null);
    }

    private static CustomerIdentification identification(VatRegime regime, boolean taxInvestment) {
        Country es = Country.create("ES", "España");
        return CustomerIdentification.create(
                Code.create(1001),
                es,
                ResidenceType.SPAIN,
                VatNumber.create(es.code(), "B12345678"),
                IdentificationType.NIF_CIF_NIE,
                PersonType.LEGAL,
                regime,
                WithholdingRate.of(new BigDecimal("15.00")),
                taxInvestment,
                LegalName.create("EMPRESA TEST S.L."),
                TradeName.create("EMPRESA TEST"),
                Activity.of(List.of("EMPP")),
                null);
    }

    @FunctionalInterface
    private interface CommercialMutator {
        void mutate(CustomerEntityCommercial c);
    }

    private static CustomerEntity entityWithCommercial(
            CommercialMutator mutator, BigDecimal riecon, String tippor) {
        CustomerEntity entity = new CustomerEntity();
        mutator.mutate(entity.getCommercial());
        entity.getCommercial().setRiecon(riecon);
        entity.getCommercial().setTippor(tippor);
        return entity;
    }
}
