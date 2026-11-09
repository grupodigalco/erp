package com.digalco.erp.provider.infrastructure.erp.wingest.mapper;

import com.digalco.erp.provider.domain.entities.Provider;
import com.digalco.erp.provider.domain.valueobjects.IsoStatus;
import com.digalco.erp.provider.domain.valueobjects.ProviderType;
import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntity;
import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntityMother;
import com.digalco.erp.provider.infrastructure.erp.wingest.testutil.ProviderMother;
import com.digalco.erp.provider.testutil.Provider3366;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ProviderEntityMapper (root facade: toEntity composition + toDomain composition + toDomain null)")
class ProviderEntityMapperTest {

    private static final PostalCodeProjection SPANISH_PROJECTION =
            new PostalCodeProjection("15010", "A Coruña", "A Coruña", "España", "ES");
    private static final String FORPAG_CODE = "30";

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
                    provider, FORPAG_CODE, SPANISH_PROJECTION);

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
                    provider, FORPAG_CODE, SPANISH_PROJECTION);

            assertThat(entity.getIdentification().getNom())
                    .isEqualTo("ACME PROVEEDORES S.L.");
        }

        @Test
        @DisplayName("identification.cif receives 'B12345678' (ES) verbatim — no prefix")
        void toEntity_identification_cif_receives_ES_vat_verbatim() {
            Provider provider = ProviderMother.aValidProvider()
                    .withFiscalCountryCode("ES")
                    .withFiscalCountryName("España")
                    .withResidenceType(ResidenceType.SPAIN)
                    .withIdentificationType(IdentificationType.NIF_CIF_NIE)
                    .withVatNumber("B12345678")
                    .build();

            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    provider, FORPAG_CODE, SPANISH_PROJECTION);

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
                    provider, FORPAG_CODE, SPANISH_PROJECTION);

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
                    provider, FORPAG_CODE, SPANISH_PROJECTION);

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
                    provider, FORPAG_CODE, SPANISH_PROJECTION);

            assertThat(entity.getCommercial().isAcreedor())
                    .as("ProviderType.CARRIER collapses to acreedor=false (binary column)")
                    .isFalse();
        }

        @Test
        @DisplayName("commercial.estiso receives the Wingest code of the isoStatus")
        void toEntity_estiso_receives_code_as_string() {
            Provider provider = ProviderMother.aValidProvider()
                    .withIsoStatus(IsoStatus.CERTIFICATE_APPROVED)
                    .build();

            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    provider, FORPAG_CODE, SPANISH_PROJECTION);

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
                    provider, FORPAG_CODE, SPANISH_PROJECTION);

            assertThat(entity.getPaymentMethod().getCoddiv())
                    .as("Currency.EUR must map to '   ' (DDL empty-sentinel) via the orchestrator → PaymentMethodMapper → CurrencyColumnCodes")
                    .isEqualTo("   ");
        }

        @Test
        @DisplayName("paymentMethod.coddiv mirrors the Currency parameter for USD")
        void toEntity_coddiv_mirrors_currency_USD() {
            Provider provider = ProviderMother.aValidProvider()
                    .withCurrency(Currency.USD)
                    .build();

            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    provider, FORPAG_CODE, SPANISH_PROJECTION);

            assertThat(entity.getPaymentMethod().getCoddiv())
                    .isEqualTo("002");
        }

        @Test
        @DisplayName("address.codpos comes from the PostalCodeProjection.postalCode() (NOT address.postalCode)")
        void toEntity_codpos_from_postalProjection_when_provided() {
            Provider provider = ProviderMother.aValidProvider()
                    .withPostalCode("99999")
                    .build();

            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    provider, FORPAG_CODE, SPANISH_PROJECTION);

            assertThat(entity.getAddress().getCodpos())
                    .as("codpos must mirror the projection.postalCode() — NOT address.postalCode()")
                    .isEqualTo("15010");
        }

        @Test
        @DisplayName("contact.tel2 stays at the entity default '' (provider has no tel2 domain source)")
        void toEntity_tel2_stays_at_empty() {
            Provider provider = ProviderMother.aValidProvider().build();

            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    provider, FORPAG_CODE, SPANISH_PROJECTION);

            assertThat(entity.getContact().getTel2())
                    .as("tel2 is always '' — provider has only one PhoneNumber")
                    .isEqualTo("");
        }

        @Test
        @DisplayName("othersFields.bloquear stores !provider.active() (BLOQUEAR is the negated active flag)")
        void toEntity_bloquear_is_inverted_active() {
            Provider provider = ProviderMother.aValidProvider()
                    .withActive(true)
                    .build();

            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    provider, FORPAG_CODE, SPANISH_PROJECTION);

            assertThat(entity.getOthersFields().isBloquear())
                    .as("BLOQUEAR is the negated active flag — active=true → BLOQUEAR=false; toDomain applies ! to round-trip back")
                    .isFalse();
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
                    null, null, SPANISH_PROJECTION)).isNull();
        }

        @Test
        @DisplayName("coddiv '002' on paymentMethod → domain.commercial().currency() == USD (root crosses the embeddable boundary)")
        void toDomain_passes_coddiv_002_through_to_commercial_currency_as_USD() {
            ProviderEntity entity = new ProviderEntity();
            entity.setCodpro(1700201);
            entity.getPaymentMethod().setCoddiv("002");

            Provider domain = ProviderEntityMapper.toDomain(
                    entity, null, SPANISH_PROJECTION);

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
                    entity, null, SPANISH_PROJECTION);

            assertThat(domain.commercial().currency()).isEqualTo(Currency.GBP);
        }

        @Test
        @DisplayName("coddiv '   ' (3 spaces — empty-sentinel) → domain.commercial().currency() == EUR")
        void toDomain_passes_coddiv_three_spaces_through_to_commercial_currency_as_EUR() {
            ProviderEntity entity = new ProviderEntity();
            entity.setCodpro(1700203);
            entity.getPaymentMethod().setCoddiv("   ");

            Provider domain = ProviderEntityMapper.toDomain(
                    entity, null, SPANISH_PROJECTION);

            assertThat(domain.commercial().currency()).isEqualTo(Currency.EUR);
        }
    }

    @Nested
    @DisplayName("toDomain: read path — the ERP payment-method name travels with the projection")
    class ReadPathPaymentMethodName {

        @Test
        @DisplayName("projection.description() → domain.paymentMethod().paymentMethod().value() carries the ERP name")
        void toDomain_with_projection_carries_the_erp_payment_method_name() {
            ProviderEntity entity = ProviderEntityMother.aValidProvider()
                    .withForpag("30")
                    .build();

            Provider domain = ProviderEntityMapper.toDomain(
                    entity,
                    new PaymentMethodProjection("30", "Recibo 30 días", false),
                    SPANISH_PROJECTION);

            assertThat(domain.paymentMethod().paymentMethod())
                    .as("the ERP 'des' resolved before the save must rehydrate the domain name")
                    .isNotNull();
            assertThat(domain.paymentMethod().paymentMethod().value())
                    .isEqualTo("Recibo 30 días");
        }

        @Test
        @DisplayName("no projection → domain.paymentMethod().paymentMethod() is null (absence)")
        void toDomain_without_projection_keeps_the_name_absent() {
            ProviderEntity entity = ProviderEntityMother.aValidProvider()
                    .withForpag("30")
                    .build();

            Provider domain = ProviderEntityMapper.toDomain(entity, null, SPANISH_PROJECTION);

            assertThat(domain.paymentMethod().paymentMethod())
                    .as("without a resolved reference there is no ERP source for the name — absence is null")
                    .isNull();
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
                    original, FORPAG_CODE, SPANISH_PROJECTION);
            Provider domain = ProviderEntityMapper.toDomain(
                    entity, null, SPANISH_PROJECTION);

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
                    original, FORPAG_CODE, SPANISH_PROJECTION);
            Provider domain = ProviderEntityMapper.toDomain(
                    entity, null, SPANISH_PROJECTION);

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
                    original, FORPAG_CODE, SPANISH_PROJECTION);
            Provider domain = ProviderEntityMapper.toDomain(
                    entity, null, SPANISH_PROJECTION);

            assertThat(domain.commercial().providerType())
                    .as("ProviderType.CARRIER is LOSSY — acreedor is a binary column so it collapses to PROVIDER on the read path. Documented in provider/docs/provider-entity-non-mapped-columns.md §6")
                    .isEqualTo(ProviderType.PROVIDER);
        }

        @Test
        @DisplayName("IsoStatus code round-trips (CERTIFICATE_APPROVED → '1' → CERTIFICATE_APPROVED)")
        void roundTrip_isoStatus_code_is_preserved() {
            Provider original = ProviderMother.aValidProvider()
                    .withCode(1700304)
                    .withIsoStatus(IsoStatus.CERTIFICATE_APPROVED)
                    .build();

            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    original, FORPAG_CODE, SPANISH_PROJECTION);
            Provider domain = ProviderEntityMapper.toDomain(
                    entity, null, SPANISH_PROJECTION);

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
                    original, FORPAG_CODE, SPANISH_PROJECTION);
            Provider domain = ProviderEntityMapper.toDomain(
                    entity, null, SPANISH_PROJECTION);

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
                    original, FORPAG_CODE, SPANISH_PROJECTION);
            Provider domain = ProviderEntityMapper.toDomain(
                    entity, null, SPANISH_PROJECTION);

            assertThat(domain.identification().legalName().value()).isEqualTo("EMPRESA TEST S.L.");
        }

        @Test
        @DisplayName("CIF (ES) round-trips via identification.cif verbatim (no prefix to strip)")
        void roundTrip_cif_ES_is_preserved() {
            Provider original = ProviderMother.aValidProvider()
                    .withCode(1700307)
                    .withFiscalCountryCode("ES")
                    .withFiscalCountryName("España")
                    .withResidenceType(ResidenceType.SPAIN)
                    .withIdentificationType(IdentificationType.NIF_CIF_NIE)
                    .withVatNumber("B12345678")
                    .build();

            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    original, FORPAG_CODE, SPANISH_PROJECTION);
            Provider domain = ProviderEntityMapper.toDomain(
                    entity, null, SPANISH_PROJECTION);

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
                    original, FORPAG_CODE, SPANISH_PROJECTION);
            Provider domain = ProviderEntityMapper.toDomain(
                    entity, null, SPANISH_PROJECTION);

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
                    original, FORPAG_CODE, SPANISH_PROJECTION);
            Provider domain = ProviderEntityMapper.toDomain(
                    entity, null, SPANISH_PROJECTION);

            assertThat(domain.commercial().currency()).isEqualTo(Currency.GBP);
        }

        @Test
        @DisplayName("bloquear ↔ active round-trips: !active on write cancels with !isBloquear() on read")
        void roundTrip_bloquear_active_preserves_active() {
            Provider original = ProviderMother.aValidProvider()
                    .withCode(1700310)
                    .withActive(true)
                    .build();

            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    original, FORPAG_CODE, SPANISH_PROJECTION);
            Provider domain = ProviderEntityMapper.toDomain(
                    entity, null, SPANISH_PROJECTION);

            // BLOQUEAR carries the negated active flag: toEntity writes !active,
            // toDomain reads !isBloquear() — the two negations cancel, so the
            // round-trip must preserve active verbatim.
            assertThat(domain.active())
                    .as("active must round-trip: BLOQUEAR stores !active on write, toDomain applies ! on read")
                    .isEqualTo(original.active());
        }
    }

    // ====================================================================
    // Canonical provider 3366 / CHG-Meridian AG (DE): the real row seeded by
    // test-support/src/main/resources/seed/wingest-proveedo.sql.
    // ====================================================================

    @Nested
    @DisplayName("Canonical provider 3366 (CHG-Meridian AG, DE) reproduces the seeded Wingest row")
    class CanonicalProvider3366 {

        @Test
        @DisplayName("toEntity writes the seeded identification columns (cif 'DE146349520', tipodni 1, tipivacl2 2, tipiva 'M', regiva '')")
        void toEntity_writes_the_seeded_identification_columns() {
            Provider provider = ProviderMother.chgMeridianAg().build();

            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    provider, Provider3366.PAYMENT_METHOD_CODE, Provider3366.POPULATION);

            assertThat(entity.getCodpro()).isEqualTo(Provider3366.CODE);
            assertThat(entity.getIdentification().getNom()).isEqualTo(Provider3366.LEGAL_NAME);
            assertThat(entity.getIdentification().getCif())
                    .as("a non-Spanish provider stores the alpha-2 prefix + the vat")
                    .isEqualTo(Provider3366.CIF_COLUMN);
            assertThat(entity.getIdentification().getTipodni()).isEqualTo(1);
            assertThat(entity.getIdentification().getTipivacl2()).isEqualTo(2);
            assertThat(entity.getIdentification().getTipiva()).isEqualTo("M");
            assertThat(entity.getIdentification().getRegiva())
                    .as("an absent VAT regime leaves REGIVA empty")
                    .isEqualTo("");
            assertThat(entity.getIdentification().getTangasfin())
                    .isEqualByComparingTo(BigDecimal.ZERO);
        }

        @Test
        @DisplayName("toEntity writes the seeded contact columns (tel1 '497515030', tel2 '', the real email and percon)")
        void toEntity_writes_the_seeded_contact_columns() {
            Provider provider = ProviderMother.chgMeridianAg().build();

            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    provider, Provider3366.PAYMENT_METHOD_CODE, Provider3366.POPULATION);

            assertThat(entity.getContact().getTel1()).isEqualTo(Provider3366.PHONE);
            assertThat(entity.getContact().getTel2()).isEqualTo("");
            assertThat(entity.getContact().getEmail()).isEqualTo(Provider3366.EMAIL);
            assertThat(entity.getContact().getPercon()).isEqualTo(Provider3366.CONTACT_PERSON);
        }

        @Test
        @DisplayName("toEntity writes the seeded address columns (call1 verbatim, codpos 'DE-64521', the 4-line usuprop)")
        void toEntity_writes_the_seeded_address_columns() {
            Provider provider = ProviderMother.chgMeridianAg().build();

            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    provider, Provider3366.PAYMENT_METHOD_CODE, Provider3366.POPULATION);

            assertThat(entity.getAddress().getCall1())
                    .as("the real address has no street type and no separate number")
                    .isEqualTo(Provider3366.STREET);
            assertThat(entity.getAddress().getCall2())
                    .as("the write path projects the city into call2; the seeded row stores the same city")
                    .isEqualTo(Provider3366.CITY);
            assertThat(entity.getAddress().getCodpos()).isEqualTo(Provider3366.POSTAL_CODE);
            assertThat(entity.getAddress().getUsuprop()).isEqualTo(Provider3366.USUPROP);
        }

        @Test
        @DisplayName("toEntity writes the seeded payment-method columns (forpag 'XI', coddiv '   ', no payment days)")
        void toEntity_writes_the_seeded_payment_columns() {
            Provider provider = ProviderMother.chgMeridianAg().build();

            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    provider, Provider3366.PAYMENT_METHOD_CODE, Provider3366.POPULATION);

            assertThat(entity.getPaymentMethod().getForpag())
                    .isEqualTo(Provider3366.PAYMENT_METHOD_CODE);
            assertThat(entity.getPaymentMethod().getCoddiv()).isEqualTo("   ");
            assertThat(entity.getPaymentMethod().getDiapag1()).isEqualTo(0);
            assertThat(entity.getPaymentMethod().getDiapag2()).isEqualTo(0);
            assertThat(entity.getPaymentMethod().getPripag()).isEqualTo(0);
            assertThat(entity.getPaymentMethod().getNumpag()).isEqualTo(0);
        }

        @Test
        @DisplayName("toDomain strips the 'DE' prefix back — the canonical vat is '146349520'")
        void toDomain_strips_the_country_prefix_back() {
            ProviderEntity entity = ProviderEntityMother.chgMeridianAg().build();

            Provider domain = ProviderEntityMapper.toDomain(
                    entity, Provider3366.PAYMENT_METHOD, Provider3366.POPULATION);

            assertThat(domain.identification().vatNumber().value())
                    .isEqualTo(Provider3366.VAT_NUMBER);
            assertThat(domain.identification().country().code().value())
                    .isEqualTo(Provider3366.COUNTRY_CODE);
            assertThat(domain.identification().residenceType()).isEqualTo(ResidenceType.EU);
            assertThat(domain.identification().identificationType())
                    .isEqualTo(IdentificationType.NIF_IVA);
        }

        @Test
        @DisplayName("The entity fixture reproduces the seeded identification, contact and address columns")
        void entity_fixture_reproduces_the_seeded_row() {
            ProviderEntity entity = ProviderEntityMother.chgMeridianAg().build();

            assertThat(entity.getCodpro()).isEqualTo(Provider3366.CODE);
            assertThat(entity.getIdentification().getNom()).isEqualTo(Provider3366.LEGAL_NAME);
            assertThat(entity.getIdentification().getCif()).isEqualTo(Provider3366.CIF_COLUMN);
            assertThat(entity.getIdentification().getTipodni()).isEqualTo(1);
            assertThat(entity.getIdentification().getTipivacl2()).isEqualTo(2);
            assertThat(entity.getIdentification().getTipiva()).isEqualTo("M");
            assertThat(entity.getIdentification().getRegiva()).isEqualTo("");
            assertThat(entity.getIdentification().getIrpfbastot()).isEqualTo(1);
            assertThat(entity.getIdentification().getGfinbastot()).isEqualTo(1);
            assertThat(entity.getCommercial().getTippor())
                    .as("the seeded row stores the 'Portes Pagados' label in TIPPOR")
                    .isEqualTo(Provider3366.SHIPPING_SERVICE);
            assertThat(entity.getCommercial().getEstiso()).isEqualTo("0");
            assertThat(entity.getPaymentMethod().getForpag()).isEqualTo(Provider3366.PAYMENT_METHOD_CODE);
            assertThat(entity.getPaymentMethod().getCoddiv()).isEqualTo("   ");
            assertThat(entity.getContact().getTel1()).isEqualTo(Provider3366.PHONE);
            assertThat(entity.getContact().getTel2()).isEqualTo("");
            assertThat(entity.getContact().getEmail()).isEqualTo(Provider3366.EMAIL);
            assertThat(entity.getContact().getPercon()).isEqualTo(Provider3366.CONTACT_PERSON);
            assertThat(entity.getAddress().getCall1()).isEqualTo(Provider3366.STREET);
            assertThat(entity.getAddress().getCall2())
                    .as("the seeded row stores the city in CALL2")
                    .isEqualTo(Provider3366.CITY);
            assertThat(entity.getAddress().getCodpos()).isEqualTo(Provider3366.POSTAL_CODE);
            assertThat(entity.getAddress().getUsuprop()).isEqualTo(Provider3366.USUPROP);
            assertThat(entity.getOthersFields().getObs())
                    .as("the seeded row carries no observations")
                    .isEqualTo("");
            assertThat(entity.getOthersFields().getCodidi()).isEqualTo("");
        }
    }
}
