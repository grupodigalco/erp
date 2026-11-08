package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.commercial;

import com.digalco.erp.provider.domain.valueobjects.IsoStatus;
import com.digalco.erp.provider.domain.valueobjects.ProviderCommercial;
import com.digalco.erp.provider.domain.valueobjects.ProviderType;
import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntity;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.name.AgentName;
import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import com.digalco.erp.shared.infrastructure.erp.wingest.commercial.CommercialReadDefaults;
import com.digalco.erp.shared.infrastructure.erp.wingest.commercial.TipporColumnLabels;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("ProviderCommercialMapper (tippor verbatim + estiso code + acreedor from ProviderType)")
class ProviderCommercialMapperTest {

    // ====================================================================
    // toEntity — ProviderCommercial VO → ProviderEntityCommercial
    //
    // The mapper writes 3 columns (tippor, estiso, acreedor) and leaves 7
    // at the entity's constructor defaults (tandespro, tandescom, codpun,
    // envped, trans, actcom, punver — DDL defaults with no domain source).
    // ====================================================================

    @Nested
    @DisplayName("toEntity: apply path — ProviderCommercial VO → Wingest commercial columns")
    class ToEntity {

        @Test
        @DisplayName("tippor receives shippingService.value() verbatim (no override matrix for provider)")
        void toEntity_tippor_receives_shippingService_verbatim() {
            ProviderEntity entity = applyToEntity(
                    aCommercial(ProviderType.PROVIDER, IsoStatus.NONE, "Portes Pagados"));

            assertThat(entity.getCommercial().getTippor())
                    .as("tippor must mirror shippingService.value() verbatim — Datom always sends the final string")
                    .isEqualTo("Portes Pagados");
        }

        @Test
        @DisplayName("tippor falls back to 'Portes Pagados' when the shipping service is absent")
        void toEntity_tippor_defaults_to_portes_pagados_when_shipping_service_is_absent() {
            ProviderEntity entity = applyToEntity(
                    aCommercial(ProviderType.PROVIDER, IsoStatus.NONE, null));

            assertThat(entity.getCommercial().getTippor())
                    .as("an absent shipping service must be written as the 'Portes Pagados' default, never null")
                    .isEqualTo(TipporColumnLabels.PORTES_PAGADOS);
        }

        @Test
        @DisplayName("estiso receives the Wingest code of the isoStatus")
        void toEntity_estiso_receives_isoStatus_code_as_string() {
            ProviderEntity entity = applyToEntity(
                    aCommercial(ProviderType.PROVIDER, IsoStatus.CERTIFICATE_APPROVED, "Portes Pagados"));

            assertThat(entity.getCommercial().getEstiso())
                    .as("estiso is the Wingest code of the isoStatus projected as a string — '1' for CERTIFICATE_APPROVED")
                    .isEqualTo("1");
        }

        @Test
        @DisplayName("estiso is stamped for IsoStatus.NONE too (the code 0 projects to '0')")
        void toEntity_estiso_receives_code_zero_for_NONE() {
            ProviderEntity entity = applyToEntity(
                    aCommercial(ProviderType.PROVIDER, IsoStatus.NONE, "Portes Pagados"));

            assertThat(entity.getCommercial().getEstiso())
                    .as("IsoStatus.NONE code 0 must project to '0' on estiso (not the empty DDL default)")
                    .isEqualTo("0");
        }

        @Test
        @DisplayName("ProviderType.CREDITOR → acreedor true")
        void toEntity_acreedor_true_with_creditor_providerType() {
            ProviderEntity entity = applyToEntity(
                    aCommercial(ProviderType.CREDITOR, IsoStatus.NONE, "Portes Pagados"));

            assertThat(entity.getCommercial().isAcreedor())
                    .as("ProviderType.CREDITOR must project to acreedor=true")
                    .isTrue();
        }

        @Test
        @DisplayName("ProviderType.PROVIDER → acreedor false")
        void toEntity_acreedor_false_with_provider_providerType() {
            ProviderEntity entity = applyToEntity(
                    aCommercial(ProviderType.PROVIDER, IsoStatus.NONE, "Portes Pagados"));

            assertThat(entity.getCommercial().isAcreedor())
                    .as("ProviderType.PROVIDER must project to acreedor=false")
                    .isFalse();
        }

        @Test
        @DisplayName("ProviderType.CARRIER → acreedor false (lossy collapse — same as PROVIDER)")
        void toEntity_acreedor_false_with_carrier_providerType() {
            ProviderEntity entity = applyToEntity(
                    aCommercial(ProviderType.CARRIER, IsoStatus.NONE, "Portes Pagados"));

            assertThat(entity.getCommercial().isAcreedor())
                    .as("ProviderType.CARRIER collapses to acreedor=false (lossy — the column is binary)")
                    .isFalse();
        }

        @Test
        @DisplayName("7 untouched columns (tandespro, tandescom, codpun, envped, trans, actcom, punver) stay at constructor defaults")
        void toEntity_seven_untouched_columns_stay_at_constructor_defaults() {
            ProviderEntity entity = applyToEntity(
                    aCommercial(ProviderType.PROVIDER, IsoStatus.NONE, "Portes Pagados"));

            assertThat(entity.getCommercial().getTandespro())
                    .as("tandespro is not mapped from the domain — stays at constructor default ZERO")
                    .isEqualByComparingTo(java.math.BigDecimal.ZERO);
            assertThat(entity.getCommercial().getTandescom())
                    .as("tandescom is not mapped from the domain — stays at constructor default ZERO")
                    .isEqualByComparingTo(java.math.BigDecimal.ZERO);
            assertThat(entity.getCommercial().getCodpun())
                    .as("codpun is not mapped from the domain — stays at constructor default 0")
                    .isEqualTo(0);
            assertThat(entity.getCommercial().isEnvped()).isFalse();
            assertThat(entity.getCommercial().isTrans()).isFalse();
            assertThat(entity.getCommercial().isActcom()).isFalse();
            assertThat(entity.getCommercial().isPunver()).isFalse();
        }
    }

    // ====================================================================
    // toDomain — read path: ProviderEntityCommercial → ProviderCommercial
    //
    // The mapper hardcodes placeholders for 3 fields (providerType is
    // derived from acreedor, transportType=PAID, agent is absent) and
    // derives shippingService from tippor. An absent value is null, never
    // an empty value object (ADR-007). currency is a parameter passed from the
    // orchestrator (ProviderEntityMapper.toDomain), never read here — that
    // is the SRP discipline mirrored from the customer mapper.
    // ====================================================================

    @Nested
    @DisplayName("toDomain: read path — ProviderEntityCommercial → ProviderCommercial")
    class ToDomain {

        @Test
        @DisplayName("acreedor=true → ProviderType.CREDITOR (round-trip closing)")
        void toDomain_acreedor_true_projects_to_CREDITOR() {
            ProviderEntity entity = new ProviderEntity();
            entity.getCommercial().setAcreedor(true);

            ProviderCommercial commercial = ProviderCommercialMapper.toDomain(
                    entity.getCommercial(), Currency.EUR);

            assertThat(commercial.providerType())
                    .as("acreedor=true on the column → ProviderType.CREDITOR on the read path")
                    .isEqualTo(ProviderType.CREDITOR);
        }

        @Test
        @DisplayName("acreedor=false → ProviderType.PROVIDER (default collapse)")
        void toDomain_acreedor_false_projects_to_PROVIDER() {
            ProviderEntity entity = new ProviderEntity();
            entity.getCommercial().setAcreedor(false);

            ProviderCommercial commercial = ProviderCommercialMapper.toDomain(
                    entity.getCommercial(), Currency.EUR);

            assertThat(commercial.providerType())
                    .as("acreedor=false on the column → ProviderType.PROVIDER (default collapse)")
                    .isEqualTo(ProviderType.PROVIDER);
        }

        @Test
        @DisplayName("transportType is always PAID (placeholder — no DDL column for it)")
        void toDomain_transportType_is_hardcoded_to_PAID() {
            ProviderEntity entity = new ProviderEntity();
            entity.getCommercial().setTippor("Portes Pagados");

            ProviderCommercial commercial = ProviderCommercialMapper.toDomain(
                    entity.getCommercial(), Currency.EUR);

            assertThat(commercial.transportType())
                    .as("transportType is the read-path placeholder — pinned to PAID regardless of tippor")
                    .isEqualTo(CommercialReadDefaults.DEFAULT_TRANSPORT_TYPE);
        }

        @Test
        @DisplayName("agent is null (placeholder — the read path has no agent source)")
        void toDomain_agent_is_null() {
            ProviderEntity entity = new ProviderEntity();

            ProviderCommercial commercial = ProviderCommercialMapper.toDomain(
                    entity.getCommercial(), Currency.EUR);

            assertThat(commercial.agent())
                    .as("agent has no ERP source on the provider read path — absence is null, never an empty value object")
                    .isNull();
        }

        @Test
        @DisplayName("currency travels as parameter from the orchestrator — EUR passes through")
        void toDomain_currency_passes_through_EUR() {
            ProviderEntity entity = new ProviderEntity();

            ProviderCommercial commercial = ProviderCommercialMapper.toDomain(
                    entity.getCommercial(), Currency.EUR);

            assertThat(commercial.currency())
                    .as("Currency.EUR passed in must yield Currency.EUR — the orchestrator owns the embeddable crossing")
                    .isEqualTo(Currency.EUR);
        }

        @Test
        @DisplayName("currency travels as parameter from the orchestrator — USD passes through (not hardcoded)")
        void toDomain_currency_passes_through_USD() {
            ProviderEntity entity = new ProviderEntity();

            ProviderCommercial commercial = ProviderCommercialMapper.toDomain(
                    entity.getCommercial(), Currency.USD);

            assertThat(commercial.currency())
                    .as("Currency.USD passed in must yield Currency.USD — proves the parameter wins and the mapper is not hardcoding the currency internally")
                    .isEqualTo(Currency.USD);
        }

        @Test
        @DisplayName("tippor verbatim → shippingService (no DDL column for transport, so the shippingService is the only transport signal on the read path)")
        void toDomain_shippingService_wraps_tippor() {
            ProviderEntity entity = new ProviderEntity();
            entity.getCommercial().setTippor("Recogerán");

            ProviderCommercial commercial = ProviderCommercialMapper.toDomain(
                    entity.getCommercial(), Currency.EUR);

            assertThat(commercial.shippingService().value())
                    .as("tippor must land on shippingService verbatim (the DDL column is the only transport signal on the read path)")
                    .isEqualTo("Recogerán");
        }

        @Test
        @DisplayName("Empty tippor → null shippingService (defensive)")
        void toDomain_empty_tippor_collapses_to_null_shippingService() {
            ProviderEntity entity = new ProviderEntity();
            entity.getCommercial().setTippor("");

            ProviderCommercial commercial = ProviderCommercialMapper.toDomain(
                    entity.getCommercial(), Currency.EUR);

            assertThat(commercial.shippingService())
                    .as("a blank tippor means absence — the shippingService is null, never an empty value object")
                    .isNull();
        }

        @Test
        @DisplayName("estiso '0' → IsoStatus.NONE (code round-trip)")
        void toDomain_estiso_zero_round_trips_to_NONE() {
            ProviderEntity entity = new ProviderEntity();
            entity.getCommercial().setEstiso("0");

            ProviderCommercial commercial = ProviderCommercialMapper.toDomain(
                    entity.getCommercial(), Currency.EUR);

            assertThat(commercial.isoStatus()).isEqualTo(IsoStatus.NONE);
        }

        @Test
        @DisplayName("estiso '1' → IsoStatus.CERTIFICATE_APPROVED (code round-trip)")
        void toDomain_estiso_one_round_trips_to_CERTIFICATE_APPROVED() {
            ProviderEntity entity = new ProviderEntity();
            entity.getCommercial().setEstiso("1");

            ProviderCommercial commercial = ProviderCommercialMapper.toDomain(
                    entity.getCommercial(), Currency.EUR);

            assertThat(commercial.isoStatus())
                    .isEqualTo(IsoStatus.CERTIFICATE_APPROVED);
        }

        @Test
        @DisplayName("estiso '3' → IsoStatus.TRIAL_APPROVED (code round-trip)")
        void toDomain_estiso_three_round_trips_to_TRIAL_APPROVED() {
            ProviderEntity entity = new ProviderEntity();
            entity.getCommercial().setEstiso("3");

            ProviderCommercial commercial = ProviderCommercialMapper.toDomain(
                    entity.getCommercial(), Currency.EUR);

            assertThat(commercial.isoStatus()).isEqualTo(IsoStatus.TRIAL_APPROVED);
        }

        @Test
        @DisplayName("estiso out of range ('9') propagates IllegalStateException — no silent coercion")
        void toDomain_estiso_out_of_range_propagates_IllegalStateException() {
            ProviderEntity entity = new ProviderEntity();
            entity.getCommercial().setEstiso("9");

            assertThatThrownBy(() -> ProviderCommercialMapper.toDomain(
                    entity.getCommercial(), Currency.EUR))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("estiso")
                    .hasMessageContaining("9");
        }
    }

    // --------------------------------------------------------------------
    // Builders
    // --------------------------------------------------------------------

    private static ProviderEntity applyToEntity(ProviderCommercial commercial) {
        ProviderEntity entity = new ProviderEntity();
        ProviderCommercialMapper.toEntity(entity, commercial);
        return entity;
    }

    private static ProviderCommercial aCommercial(ProviderType providerType, IsoStatus isoStatus, String tippor) {
        return new ProviderCommercial(
                providerType,
                isoStatus,
                AgentName.create("Zoca"),
                TransportType.PAID,
                ShippingServiceName.create(tippor),
                Currency.EUR);
    }
}
