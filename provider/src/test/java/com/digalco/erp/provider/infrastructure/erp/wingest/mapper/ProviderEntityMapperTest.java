package com.digalco.erp.provider.infrastructure.erp.wingest.mapper;

import com.digalco.erp.provider.domain.entities.Provider;
import com.digalco.erp.provider.domain.valueobjects.IsoStatus;
import com.digalco.erp.provider.domain.valueobjects.ProviderType;
import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntity;
import com.digalco.erp.provider.infrastructure.erp.wingest.testutil.ProviderMother;
import com.digalco.erp.shared.domain.valueobjects.payment.Currency;
import com.digalco.erp.shared.infrastructure.erp.projection.PaymentMethodProjection;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ProviderEntityMapper (root facade: toEntity composition + toDomain composition + toDomain null)")
class ProviderEntityMapperTest {

    private static final PostalCodeProjection SPANISH_PROJECTION =
            new PostalCodeProjection("15010", "A Coruña", "A Coruña", "España", "ES");
    private static final PaymentMethodProjection FORPAG_PROJECTION =
            new PaymentMethodProjection("30", "Recibo 30 días", false);

    // ====================================================================
    // toEntity composition: every seam receives its sub-mapper's output
    // and the root crosses the embeddable boundary for coddiv.
    // ====================================================================

    @Nested
    @DisplayName("toEntity: composition — Provider aggregate → ProviderEntity (root facade)")
    class ToEntityComposition {

        @Test
        @DisplayName("codpro writes from provider.identification().code() (PK)")
        void toEntity_codpro_writes_from_identification_code() {
            Provider provider = ProviderMother.aValidProvider()
                    .withCode(1700201)
                    .build();

            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    provider, SPANISH_PROJECTION, FORPAG_PROJECTION, Currency.EUR);

            assertThat(entity.getCodpro())
                    .as("codpro must mirror provider.identification().code().value()")
                    .isEqualTo(1700201);
        }

        @Test
        @DisplayName("identification.nom receives the legalName verbatim")
        void toEntity_identification_nom_receives_legalName_verbatim() {
            Provider provider = ProviderMother.aValidProvider()
                    .withLegalName("ACME PROVEEDORES S.L.")
                    .build();

            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    provider, SPANISH_PROJECTION, FORPAG_PROJECTION, Currency.EUR);

            assertThat(entity.getIdentification().getNom())
                    .isEqualTo("ACME PROVEEDORES S.L.");
        }

        @Test
        @DisplayName("identification.cif receives 'B12345678' (ES) verbatim — no prefix")
        void toEntity_identification_cif_receives_ES_vat_verbatim() {
            Provider provider = ProviderMother.aValidProvider()
                    .withFiscalCountryCode("ES")
                    .withVatNumber("B12345678")
                    .build();

            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    provider, SPANISH_PROJECTION, FORPAG_PROJECTION, Currency.EUR);

            assertThat(entity.getIdentification().getCif())
                    .as("ES customer must store the vat verbatim — no alpha-2 prefix")
                    .isEqualTo("B12345678");
        }

        @Test
        @DisplayName("commercial.acreedor mirrors ProviderType.CREDITOR → true")
        void toEntity_acreedor_true_with_creditor_providerType() {
            Provider provider = ProviderMother.aValidProvider()
                    .withProviderType(ProviderType.CREDITOR)
                    .build();

            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    provider, SPANISH_PROJECTION, FORPAG_PROJECTION, Currency.EUR);

            assertThat(entity.getCommercial().isAcreedor())
                    .isTrue();
        }

        @Test
        @DisplayName("commercial.acreedor mirrors ProviderType.PROVIDER → false")
        void toEntity_acreedor_false_with_provider_providerType() {
            Provider provider = ProviderMother.aValidProvider()
                    .withProviderType(ProviderType.PROVIDER)
                    .build();

            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    provider, SPANISH_PROJECTION, FORPAG_PROJECTION, Currency.EUR);

            assertThat(entity.getCommercial().isAcreedor())
                    .isFalse();
        }

        @Test
        @DisplayName("commercial.acreedor mirrors ProviderType.CARRIER → false (lossy — same as PROVIDER)")
        void toEntity_acreedor_false_with_carrier_providerType() {
            Provider provider = ProviderMother.aValidProvider()
                    .withProviderType(ProviderType.CARRIER)
                    .build();

            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    provider, SPANISH_PROJECTION, FORPAG_PROJECTION, Currency.EUR);

            assertThat(entity.getCommercial().isAcreedor())
                    .as("ProviderType.CARRIER collapses to acreedor=false (binary column)")
                    .isFalse();
        }

        @Test
        @DisplayName("commercial.estiso receives String.valueOf(isoStatus.ordinal())")
        void toEntity_estiso_receives_ordinal_as_string() {
            Provider provider = ProviderMother.aValidProvider()
                    .withIsoStatus(IsoStatus.CERTIFICATE_APPROVED)
                    .build();

            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    provider, SPANISH_PROJECTION, FORPAG_PROJECTION, Currency.EUR);

            assertThat(entity.getCommercial().getEstiso())
                    .isEqualTo("1");
        }

        @Test
        @DisplayName("paymentMethod.coddiv mirrors the Currency parameter via the orchestrator (PaymentMethodMapper receives Currency.EUR)")
        void toEntity_coddiv_mirrors_currency_EUR_via_orchestrator() {
            Provider provider = ProviderMother.aValidProvider()
                    .withCurrency(Currency.EUR)
                    .build();

            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    provider, SPANISH_PROJECTION, FORPAG_PROJECTION, Currency.EUR);

            assertThat(entity.getPaymentMethod().getCoddiv())
                    .as("Currency.EUR must map to '   ' (DDL empty-sentinel) via the orchestrator → PaymentMethodMapper → CurrencyColumnTranslator")
                    .isEqualTo("   ");
        }

        @Test
        @DisplayName("paymentMethod.coddiv mirrors the Currency parameter for USD")
        void toEntity_coddiv_mirrors_currency_USD() {
            Provider provider = ProviderMother.aValidProvider()
                    .withCurrency(Currency.USD)
                    .build();

            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    provider, SPANISH_PROJECTION, FORPAG_PROJECTION, Currency.USD);

            assertThat(entity.getPaymentMethod().getCoddiv())
                    .isEqualTo("002");
        }

        @Test
        @DisplayName("address.codpos comes from the PostalCodeProjection.codpos() (NOT address.postalCode)")
        void toEntity_codpos_from_postalProjection_when_provided() {
            Provider provider = ProviderMother.aValidProvider()
                    .withPostalCode("99999")
                    .build();

            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    provider, SPANISH_PROJECTION, FORPAG_PROJECTION, Currency.EUR);

            assertThat(entity.getAddress().getCodpos())
                    .as("codpos must mirror the projection.codpos() — NOT address.postalCode()")
                    .isEqualTo("15010");
        }

        @Test
        @DisplayName("contact.tel2 stays at the entity default '' (provider has no tel2 domain source)")
        void toEntity_tel2_stays_at_empty() {
            Provider provider = ProviderMother.aValidProvider().build();

            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    provider, SPANISH_PROJECTION, FORPAG_PROJECTION, Currency.EUR);

            assertThat(entity.getContact().getTel2())
                    .as("tel2 is always '' — provider has only one PhoneNumber")
                    .isEqualTo("");
        }

        @Test
        @DisplayName("othersFields.bloquear mirrors provider.active() verbatim (no inversion on apply)")
        void toEntity_bloquear_mirrors_active_verbatim() {
            Provider provider = ProviderMother.aValidProvider()
                    .withActive(true)
                    .build();

            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    provider, SPANISH_PROJECTION, FORPAG_PROJECTION, Currency.EUR);

            assertThat(entity.getOthersFields().isBloquear())
                    .as("bloquear must mirror provider.active() verbatim on the apply path — inversion happens in the root's toDomain")
                    .isTrue();
        }
    }

    // ====================================================================
    // toDomain composition: coddiv → Currency crosses the embeddable
    // boundary at the root; the sub-mappers never read coddiv themselves
    // (SRP discipline mirrored from customer).
    // ====================================================================

    @Nested
    @DisplayName("toDomain: composition — ProviderEntity → Provider (root facade)")
    class ToDomainComposition {

        @Test
        @DisplayName("toDomain(null) → null (early-return guard)")
        void toDomain_null_returns_null() {
            assertThat(ProviderEntityMapper.toDomain(
                    null, SPANISH_PROJECTION, FORPAG_PROJECTION, Currency.EUR)).isNull();
        }

        @Test
        @DisplayName("coddiv '002' on paymentMethod → domain.commercial().currency() == USD (root crosses the embeddable boundary)")
        void toDomain_passes_coddiv_002_through_to_commercial_currency_as_USD() {
            ProviderEntity entity = new ProviderEntity();
            entity.setCodpro(1700201);
            entity.getPaymentMethod().setCoddiv("002");

            Provider domain = ProviderEntityMapper.toDomain(
                    entity, SPANISH_PROJECTION, FORPAG_PROJECTION, Currency.USD);

            assertThat(domain.commercial().currency())
                    .as("coddiv '002' on paymentMethod must surface as Currency.USD on commercial.currency() — the root ProviderEntityMapper.toDomain is the ONLY place that crosses the embeddable boundary")
                    .isEqualTo(Currency.USD);
        }

        @Test
        @DisplayName("coddiv '003' → domain.commercial().currency() == GBP")
        void toDomain_passes_coddiv_003_through_to_commercial_currency_as_GBP() {
            ProviderEntity entity = new ProviderEntity();
            entity.setCodpro(1700202);
            entity.getPaymentMethod().setCoddiv("003");

            Provider domain = ProviderEntityMapper.toDomain(
                    entity, SPANISH_PROJECTION, FORPAG_PROJECTION, Currency.GBP);

            assertThat(domain.commercial().currency()).isEqualTo(Currency.GBP);
        }

        @Test
        @DisplayName("coddiv '   ' (3 spaces — empty-sentinel) → domain.commercial().currency() == EUR")
        void toDomain_passes_coddiv_three_spaces_through_to_commercial_currency_as_EUR() {
            ProviderEntity entity = new ProviderEntity();
            entity.setCodpro(1700203);
            entity.getPaymentMethod().setCoddiv("   ");

            Provider domain = ProviderEntityMapper.toDomain(
                    entity, SPANISH_PROJECTION, FORPAG_PROJECTION, Currency.EUR);

            assertThat(domain.commercial().currency()).isEqualTo(Currency.EUR);
        }
    }

    // ====================================================================
    // Round-trip: toEntity → toDomain preserves the keys that DO round-trip
    // and documents the keys that DON'T (lossy mappings).
    // ====================================================================

    @Nested
    @DisplayName("Round-trip: toEntity → toDomain preserves the contract (with documented lossy mappings)")
    class RoundTrip {

        @Test
        @DisplayName("ProviderType.PROVIDER round-trips (no lossy collapse)")
        void roundTrip_providerType_PROVIDER_is_preserved() {
            Provider original = ProviderMother.aValidProvider()
                    .withCode(1700301)
                    .withProviderType(ProviderType.PROVIDER)
                    .build();

            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    original, SPANISH_PROJECTION, FORPAG_PROJECTION, Currency.EUR);
            Provider domain = ProviderEntityMapper.toDomain(
                    entity, SPANISH_PROJECTION, FORPAG_PROJECTION, Currency.EUR);

            assertThat(domain.commercial().providerType())
                    .as("ProviderType.PROVIDER round-trips via acreedor=false → PROVIDER")
                    .isEqualTo(ProviderType.PROVIDER);
        }

        @Test
        @DisplayName("ProviderType.CREDITOR round-trips (no lossy collapse)")
        void roundTrip_providerType_CREDITOR_is_preserved() {
            Provider original = ProviderMother.aValidProvider()
                    .withCode(1700302)
                    .withProviderType(ProviderType.CREDITOR)
                    .build();

            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    original, SPANISH_PROJECTION, FORPAG_PROJECTION, Currency.EUR);
            Provider domain = ProviderEntityMapper.toDomain(
                    entity, SPANISH_PROJECTION, FORPAG_PROJECTION, Currency.EUR);

            assertThat(domain.commercial().providerType())
                    .as("ProviderType.CREDITOR round-trips via acreedor=true → CREDITOR")
                    .isEqualTo(ProviderType.CREDITOR);
        }

        @Test
        @DisplayName("ProviderType.CARRIER LOSES the discriminator — round-trips as ProviderType.PROVIDER (lossy, documented)")
        void roundTrip_providerType_CARRIER_collapses_to_PROVIDER() {
            Provider original = ProviderMother.aValidProvider()
                    .withCode(1700303)
                    .withProviderType(ProviderType.CARRIER)
                    .build();

            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    original, SPANISH_PROJECTION, FORPAG_PROJECTION, Currency.EUR);
            Provider domain = ProviderEntityMapper.toDomain(
                    entity, SPANISH_PROJECTION, FORPAG_PROJECTION, Currency.EUR);

            assertThat(domain.commercial().providerType())
                    .as("ProviderType.CARRIER is LOSSY — acreedor is a binary column so it collapses to PROVIDER on the read path. Documented in provider/docs/provider-entity-non-mapped-columns.md §6")
                    .isEqualTo(ProviderType.PROVIDER);
        }

        @Test
        @DisplayName("IsoStatus ordinal round-trips (CREDENTIAL_APPROVED → '1' → CERTIFICATE_APPROVED)")
        void roundTrip_isoStatus_ordinal_is_preserved() {
            Provider original = ProviderMother.aValidProvider()
                    .withCode(1700304)
                    .withIsoStatus(IsoStatus.CERTIFICATE_APPROVED)
                    .build();

            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    original, SPANISH_PROJECTION, FORPAG_PROJECTION, Currency.EUR);
            Provider domain = ProviderEntityMapper.toDomain(
                    entity, SPANISH_PROJECTION, FORPAG_PROJECTION, Currency.EUR);

            assertThat(domain.commercial().isoStatus())
                    .isEqualTo(IsoStatus.CERTIFICATE_APPROVED);
        }

        @Test
        @DisplayName("codpro (PK) round-trips via entity.codpro ↔ provider.identification().code()")
        void roundTrip_codpro_is_preserved() {
            Provider original = ProviderMother.aValidProvider()
                    .withCode(1700305)
                    .build();

            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    original, SPANISH_PROJECTION, FORPAG_PROJECTION, Currency.EUR);
            Provider domain = ProviderEntityMapper.toDomain(
                    entity, SPANISH_PROJECTION, FORPAG_PROJECTION, Currency.EUR);

            assertThat(domain.identification().code().value())
                    .as("codpro (PK) must round-trip via entity.codpro ↔ provider.identification().code()")
                    .isEqualTo(1700305);
        }

        @Test
        @DisplayName("legalName (ES) round-trips via identification.nom verbatim")
        void roundTrip_legalName_is_preserved() {
            Provider original = ProviderMother.aValidProvider()
                    .withCode(1700306)
                    .withLegalName("EMPRESA TEST S.L.")
                    .build();

            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    original, SPANISH_PROJECTION, FORPAG_PROJECTION, Currency.EUR);
            Provider domain = ProviderEntityMapper.toDomain(
                    entity, SPANISH_PROJECTION, FORPAG_PROJECTION, Currency.EUR);

            assertThat(domain.identification().legalName().value()).isEqualTo("EMPRESA TEST S.L.");
        }

        @Test
        @DisplayName("CIF (ES) round-trips via identification.cif verbatim (no prefix to strip)")
        void roundTrip_cif_ES_is_preserved() {
            Provider original = ProviderMother.aValidProvider()
                    .withCode(1700307)
                    .withFiscalCountryCode("ES")
                    .withVatNumber("B12345678")
                    .build();

            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    original, SPANISH_PROJECTION, FORPAG_PROJECTION, Currency.EUR);
            Provider domain = ProviderEntityMapper.toDomain(
                    entity, SPANISH_PROJECTION, FORPAG_PROJECTION, Currency.EUR);

            assertThat(domain.identification().vatNumber().value())
                    .isEqualTo("B12345678");
        }

        @Test
        @DisplayName("Currency USD round-trips via coddiv '002' (orchestrator crosses the embeddable boundary)")
        void roundTrip_currency_USD_is_preserved() {
            Provider original = ProviderMother.aValidProvider()
                    .withCode(1700308)
                    .withCurrency(Currency.USD)
                    .build();

            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    original, SPANISH_PROJECTION, FORPAG_PROJECTION, Currency.USD);
            Provider domain = ProviderEntityMapper.toDomain(
                    entity, SPANISH_PROJECTION, FORPAG_PROJECTION, Currency.USD);

            assertThat(domain.commercial().currency()).isEqualTo(Currency.USD);
        }

        @Test
        @DisplayName("Currency GBP round-trips via coddiv '003'")
        void roundTrip_currency_GBP_is_preserved() {
            Provider original = ProviderMother.aValidProvider()
                    .withCode(1700309)
                    .withCurrency(Currency.GBP)
                    .build();

            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    original, SPANISH_PROJECTION, FORPAG_PROJECTION, Currency.GBP);
            Provider domain = ProviderEntityMapper.toDomain(
                    entity, SPANISH_PROJECTION, FORPAG_PROJECTION, Currency.GBP);

            assertThat(domain.commercial().currency()).isEqualTo(Currency.GBP);
        }

        @Test
        @DisplayName("bloquear ↔ active does NOT round-trip (root inverts active=!bloquear on read) — documented asymmetry")
        void roundTrip_bloquear_active_is_INVERTED_by_read_path() {
            Provider original = ProviderMother.aValidProvider()
                    .withCode(1700310)
                    .withActive(true)
                    .build();

            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    original, SPANISH_PROJECTION, FORPAG_PROJECTION, Currency.EUR);
            Provider domain = ProviderEntityMapper.toDomain(
                    entity, SPANISH_PROJECTION, FORPAG_PROJECTION, Currency.EUR);

            assertThat(domain.active())
                    .as("active is INVERTED by the read path — toEntity mirrors (bloquear=true when active=true), but toDomain returns active=!bloquear. The round-trip therefore flips active. Documented behaviour, not a bug.")
                    .isFalse();
        }
    }
}
