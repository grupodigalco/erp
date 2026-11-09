package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.identification;

import com.digalco.erp.customer.domain.valueobjects.Activity;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.customer.domain.valueobjects.GroupCode;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntityMother;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.name.LegalName;
import com.digalco.erp.shared.domain.valueobjects.person.PersonType;
import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;
import com.digalco.erp.shared.domain.valueobjects.identity.VatNumber;
import com.digalco.erp.shared.domain.valueobjects.tax.WithholdingRate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("IdentificationMapper (facade: toEntity + toDomain + resolveTaxInvestment)")
class IdentificationMapperTest {

    private static final PostalCodeProjection SPANISH_PROJECTION =
            new PostalCodeProjection("15010", "A Coruña", "A Coruña", "España", "ES");

    @Nested
    @DisplayName("toEntity (apply path — domain VO → Wingest columns)")
    class ToEntity {

        @Test
        @DisplayName("Happy path: every identification column receives the projected value")
        void toEntity_happyPath_writes_every_column() {
            Country es = Country.create("ES", "España");
            CustomerIdentification id = CustomerIdentification.create(
                    Code.create(1001),
                    es,
                    ResidenceType.SPAIN,
                    VatNumber.create(es.code(), "B12345678"),
                    IdentificationType.NIF_CIF_NIE,
                    PersonType.LEGAL,
                    VatRegime.of("R1"),
                    WithholdingRate.of(new BigDecimal("15.00")),
                    false,
                    new LegalName("EMPRESA TEST S.L."),
                    new TradeName("EMPRESA TEST"),
                    Activity.create(List.of("EMPP")),
                    GroupCode.create(42));

            CustomerEntity entity = new CustomerEntity();
            IdentificationMapper.toEntity(entity, id);

            var w = entity.getIdentification();
            assertThat(entity.getCodcli()).isEqualTo(1001);
            assertThat(w.getNom()).isEqualTo("EMPRESA TEST S.L.");
            assertThat(w.getNomcom()).isEqualTo("EMPRESA TEST");
            assertThat(w.getCif()).isEqualTo("B12345678");
            assertThat(w.getTipodni())
                    .as("tipodni delegates to TipodniColumnTranslator.toColumn — NIF_CIF_NIE = 0")
                    .isEqualTo(0);
            assertThat(w.getTipivacl2()).isEqualTo(1);
            assertThat(w.getTipivacli()).isEqualTo("M");
            assertThat(w.getCodter()).isEqualTo("42");
            assertThat(w.getEsvies())
                    .as("esvies = (identificationType == NIF_IVA)")
                    .isFalse();
            assertThat(w.getRegiva()).isEqualTo("R1");
            assertThat(w.getTanirpf()).isEqualByComparingTo(new BigDecimal("15.00"));
        }

        @Test
        @DisplayName("legalName over 120 chars → nom truncated to 120 (NOM_MAX DDL cap)")
        void toEntity_legalName_over_120_chars_truncates_nom() {
            String longName = "X".repeat(150);
            CustomerIdentification id = identificationBuilder()
                    .withLegalName(new LegalName(longName))
                    .build();

            CustomerEntity entity = new CustomerEntity();
            IdentificationMapper.toEntity(entity, id);

            assertThat(entity.getIdentification().getNom())
                    .hasSize(120)
                    .isEqualTo(longName.substring(0, 120));
        }

        @Test
        @DisplayName("tradeName over 50 chars → nomcom truncated to 50 (NOMCOM_MAX DDL cap)")
        void toEntity_tradeName_over_50_chars_truncates_nomcom() {
            String longTradeName = "Asociación Para La Prevención Del Cancer de Mama en Mujeres";
            CustomerIdentification id = identificationBuilder()
                    .withTradeName(new TradeName(longTradeName))
                    .build();

            CustomerEntity entity = new CustomerEntity();
            IdentificationMapper.toEntity(entity, id);

            assertThat(entity.getIdentification().getNomcom())
                    .hasSize(50)
                    .isEqualTo(longTradeName.substring(0, 50));
        }

        @Test
        @DisplayName("PT customer → cif prefixed with 'PT' (delegates to CifColumnTranslator)")
        void toEntity_pt_customer_prefixes_cif() {
            Country pt = Country.create("PT", "Portugal");
            CustomerIdentification id = CustomerIdentification.create(
                    Code.create(2002),
                    pt,
                    ResidenceType.EU,
                    VatNumber.create(pt.code(), "123456789"),
                    IdentificationType.NIF_CIF_NIE,
                    PersonType.LEGAL,
                    VatRegime.of("R1"),
                    null,
                    false,
                    new LegalName("ACME LDA"),
                    new TradeName("ACME"),
                    Activity.create(List.of("EMPP")),
                    null);

            CustomerEntity entity = new CustomerEntity();
            IdentificationMapper.toEntity(entity, id);

            assertThat(entity.getIdentification().getCif()).isEqualTo("PT123456789");
        }

        @Test
        @DisplayName("identificationType.NIF_IVA → esvies = true (only positive marker)")
        void toEntity_NIF_IVA_sets_esvies_true() {
            CustomerIdentification id = identificationBuilder()
                    .withIdentificationType(IdentificationType.NIF_IVA)
                    .build();

            CustomerEntity entity = new CustomerEntity();
            IdentificationMapper.toEntity(entity, id);

            assertThat(entity.getIdentification().getEsvies()).isTrue();
        }

        @Test
        @DisplayName("identificationType other than NIF_IVA → esvies = false (parameterized)")
        void toEntity_non_NIF_IVA_sets_esvies_false() {
            for (IdentificationType type : IdentificationType.values()) {
                if (type == IdentificationType.NIF_IVA) {
                    continue;
                }
                CustomerIdentification id = identificationBuilder()
                        .withIdentificationType(type)
                        .build();
                CustomerEntity entity = new CustomerEntity();
                IdentificationMapper.toEntity(entity, id);

                assertThat(entity.getIdentification().getEsvies())
                        .as("esvies must be false for every type except NIF_IVA, was %s", type)
                        .isFalse();
            }
        }

        @Test
        @DisplayName("Every identificationType projects to tipodni via TipodniColumnTranslator (decoupled from enum ordinal)")
        void toEntity_every_identificationType_delegates_to_tipodni_translator() {
            CustomerEntity nifCif = new CustomerEntity();
            IdentificationMapper.toEntity(nifCif,
                    identificationBuilder().withIdentificationType(IdentificationType.NIF_CIF_NIE).build());
            CustomerEntity nifIva = new CustomerEntity();
            IdentificationMapper.toEntity(nifIva,
                    identificationBuilder().withIdentificationType(IdentificationType.NIF_IVA).build());
            CustomerEntity passport = new CustomerEntity();
            IdentificationMapper.toEntity(passport,
                    identificationBuilder().withIdentificationType(IdentificationType.PASSPORT).build());

            assertThat(nifCif.getIdentification().getTipodni()).isEqualTo(0);
            assertThat(nifIva.getIdentification().getTipodni()).isEqualTo(1);
            assertThat(passport.getIdentification().getTipodni()).isEqualTo(2);
        }

        @Test
        @DisplayName("ResidenceType.SPAIN → tipivacl2 = 1 (delegates to ResidenceTypeColumnTranslator)")
        void toEntity_residenceType_SPAIN_writes_tipivacl2_1() {
            CustomerIdentification id = identificationBuilder()
                    .withResidenceType(ResidenceType.SPAIN)
                    .build();

            CustomerEntity entity = new CustomerEntity();
            IdentificationMapper.toEntity(entity, id);

            assertThat(entity.getIdentification().getTipivacl2()).isEqualTo(1);
        }

        @Test
        @DisplayName("ResidenceType.EU → tipivacl2 = 2")
        void toEntity_residenceType_EU_writes_tipivacl2_2() {
            CustomerIdentification id = identificationBuilder()
                    .withResidenceType(ResidenceType.EU)
                    .build();

            CustomerEntity entity = new CustomerEntity();
            IdentificationMapper.toEntity(entity, id);

            assertThat(entity.getIdentification().getTipivacl2()).isEqualTo(2);
        }

        @Test
        @DisplayName("VatRegime 'R2' (intra-community) → tipivacli = 'D' on identification, NOT othersFields")
        void toEntity_vatRegime_R2_writes_tipivacli_D_on_identification() {
            CustomerIdentification id = identificationBuilder()
                    .withVatRegime(VatRegime.of("R2"))
                    .build();

            CustomerEntity entity = new CustomerEntity();
            IdentificationMapper.toEntity(entity, id);

            assertThat(entity.getIdentification().getTipivacli()).isEqualTo("D");
            assertThat(hasField(entity.getOthersFields(), "tipivacli"))
                    .as("After the refactor, tipivacli must NOT live on othersFields")
                    .isFalse();
        }

        @Test
        @DisplayName("VatRegime 'R3' (exempt) → tipivacli = 'E' on identification")
        void toEntity_vatRegime_R3_writes_tipivacli_E_on_identification() {
            CustomerIdentification id = identificationBuilder()
                    .withVatRegime(VatRegime.of("R3"))
                    .build();

            CustomerEntity entity = new CustomerEntity();
            IdentificationMapper.toEntity(entity, id);

            assertThat(entity.getIdentification().getTipivacli()).isEqualTo("E");
        }

        @Test
        @DisplayName("VatRegime 'R1' → tipivacli = 'M' (default fallback on classification)")
        void toEntity_vatRegime_R1_writes_tipivacli_M() {
            CustomerIdentification id = identificationBuilder()
                    .withVatRegime(VatRegime.of("R1"))
                    .build();

            CustomerEntity entity = new CustomerEntity();
            IdentificationMapper.toEntity(entity, id);

            assertThat(entity.getIdentification().getTipivacli()).isEqualTo("M");
        }

        @Test
        @DisplayName("VatRegime 'R1' → regiva = 'R1' (projected verbatim)")
        void toEntity_vatRegime_R1_writes_regiva_R1() {
            CustomerIdentification id = identificationBuilder()
                    .withVatRegime(VatRegime.of("R1"))
                    .build();

            CustomerEntity entity = new CustomerEntity();
            IdentificationMapper.toEntity(entity, id);

            assertThat(entity.getIdentification().getRegiva()).isEqualTo("R1");
        }

        @Test
        @DisplayName("null vatRegime → regiva on entity is NOT overwritten (preserves the column value)")
        void toEntity_null_vatRegime_preserves_entity_regiva() {
            CustomerIdentification id = identificationBuilder()
                    .withVatRegime(null)
                    .build();
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withRegiva("ZZ")
                    .build();

            IdentificationMapper.toEntity(entity, id);

            assertThat(entity.getIdentification().getRegiva())
                    .as("A null VatRegime VO must NOT overwrite the persisted REGIVA column")
                    .isEqualTo("ZZ");
        }

        @Test
        @DisplayName("WithholdingRate 15.00 → tanirpf = 15.00 (projected verbatim)")
        void toEntity_withholdings_15_writes_tanirpf_15() {
            CustomerIdentification id = identificationBuilder()
                    .withWithholdings(WithholdingRate.of(new BigDecimal("15.00")))
                    .build();

            CustomerEntity entity = new CustomerEntity();
            IdentificationMapper.toEntity(entity, id);

            assertThat(entity.getIdentification().getTanirpf())
                    .isEqualByComparingTo(new BigDecimal("15.00"));
        }

        @Test
        @DisplayName("null withholdings → tanirpf on entity is NOT overwritten (preserves the column value)")
        void toEntity_null_withholdings_preserves_entity_tanirpf() {
            CustomerIdentification id = identificationBuilder()
                    .withWithholdings(null)
                    .build();
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withTanirpf(new BigDecimal("99.99"))
                    .build();

            IdentificationMapper.toEntity(entity, id);

            assertThat(entity.getIdentification().getTanirpf())
                    .as("A null WithholdingRate VO must NOT overwrite the persisted TANIRPF column")
                    .isEqualByComparingTo(new BigDecimal("99.99"));
        }

        @Test
        @DisplayName("GroupCode(42) → codter = '42' on identification, NOT othersFields")
        void toEntity_groupCode_42_writes_codter_42_on_identification() {
            CustomerIdentification id = identificationBuilder()
                    .withGroupCode(GroupCode.create(42))
                    .build();

            CustomerEntity entity = new CustomerEntity();
            IdentificationMapper.toEntity(entity, id);

            assertThat(entity.getIdentification().getCodter()).isEqualTo("42");
            assertThat(hasField(entity.getOthersFields(), "codter"))
                    .as("After the refactor, codter must NOT live on othersFields")
                    .isFalse();
        }

        @Test
        @DisplayName("null groupCode → codter = '' (default empty, NOT written from othersFields)")
        void toEntity_null_groupCode_writes_empty_codter() {
            CustomerIdentification id = identificationBuilder()
                    .withGroupCode(null)
                    .build();

            CustomerEntity entity = new CustomerEntity();
            IdentificationMapper.toEntity(entity, id);

            assertThat(entity.getIdentification().getCodter()).isEqualTo("");
            assertThat(hasField(entity.getOthersFields(), "codter"))
                    .as("After the refactor, codter must NOT live on othersFields")
                    .isFalse();
        }

        @Test
        @DisplayName("esvies on identification (NOT othersFields) — proof of the field move")
        void toEntity_esvies_lives_on_identification_not_othersFields() {
            CustomerIdentification id = identificationBuilder()
                    .withIdentificationType(IdentificationType.NIF_IVA)
                    .build();

            CustomerEntity entity = new CustomerEntity();
            IdentificationMapper.toEntity(entity, id);

            assertThat(entity.getIdentification().getEsvies()).isTrue();
            assertThat(hasField(entity.getOthersFields(), "esvies"))
                    .as("After the refactor, esvies must NOT live on othersFields")
                    .isFalse();
        }
    }

    @Nested
    @DisplayName("toDomain (read path — Wingest columns → domain VO)")
    class ToDomain {

        @Test
        @DisplayName("Full entity + ES projection round-trips into a complete CustomerIdentification (tipodni=0 → NIF_CIF_NIE)")
        void toDomain_full_entity_round_trips_into_complete_identification() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(7777771)
                    .withCif("B12345678")
                    .withRegiva("R1")
                    .withTanirpf(new BigDecimal("15.00"))
                    .withTipivacl2(1)
                    .withTipivacli("M")
                    .withCodter("42")
                    .withTipodni(0)
                    .build();

            CustomerIdentification id = IdentificationMapper.toDomain(entity, SPANISH_PROJECTION, entity.getCommercial().getTipcli());

            assertThat(id.code().value()).isEqualTo(7777771);
            assertThat(id.country().code().value()).isEqualTo("ES");
            assertThat(id.country().name()).isEqualTo("España");
            assertThat(id.residenceType()).isEqualTo(ResidenceType.SPAIN);
            assertThat(id.vatNumber().value()).isEqualTo("B12345678");
            assertThat(id.identificationType())
                    .as("tipodni=0 projects to NIF_CIF_NIE via TipodniColumnTranslator.toDomain")
                    .isEqualTo(IdentificationType.NIF_CIF_NIE);
            assertThat(id.personType())
                    .as("Mother defaults commercial.tipcli='PAR' → PersonTypeColumnResolver.toDomain → PHYSICAL (bug fix: was hardcoded LEGAL)")
                    .isEqualTo(PersonType.PHYSICAL);
            assertThat(id.vatRegime()).isNotNull();
            assertThat(id.vatRegime().code()).isEqualTo("R1");
            assertThat(id.withholdings()).isNotNull();
            assertThat(id.withholdings().value()).isEqualByComparingTo(new BigDecimal("15.00"));
            assertThat(id.legalName().value()).isEqualTo("DEFAULT NOMBRE S.L.");
            assertThat(id.tradeName().value()).isEqualTo("DEFAULT NOMBRE COMERCIAL");
            assertThat(id.groupCode()).isNotNull();
            assertThat(id.groupCode().value()).isEqualTo(42);
        }

        @Test
        @DisplayName("tipodni=1 (DDL DEFAULT) projects to NIF_IVA — proves the read path now reflects the column (bug fix)")
        void toDomain_tipodni_1_projects_to_NIF_IVA() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(7777772)
                    .withTipodni(1)
                    .build();

            CustomerIdentification id = IdentificationMapper.toDomain(entity, SPANISH_PROJECTION, entity.getCommercial().getTipcli());

            assertThat(id.identificationType())
                    .as("Before the refactor, the read path always returned NIF_CIF_NIE — NIF_IVA was lost")
                    .isEqualTo(IdentificationType.NIF_IVA);
        }

        @Test
        @DisplayName("tipodni=2 projects to PASSPORT — proves the read path now reflects the column (bug fix)")
        void toDomain_tipodni_2_projects_to_PASSPORT() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(7777773)
                    .withTipodni(2)
                    .build();

            CustomerIdentification id = IdentificationMapper.toDomain(entity, SPANISH_PROJECTION, entity.getCommercial().getTipcli());

            assertThat(id.identificationType())
                    .as("Before the refactor, PASSPORT was unreachable from the read path — it always returned NIF_CIF_NIE")
                    .isEqualTo(IdentificationType.PASSPORT);
        }

        @Test
        @DisplayName("Every persisted tipodni (0..6) projects to its corresponding IdentificationType — bug fix coverage")
        void toDomain_every_tipodni_value_projects_to_corresponding_identificationType() {
            IdentificationType[] expected = {
                    IdentificationType.NIF_CIF_NIE,
                    IdentificationType.NIF_IVA,
                    IdentificationType.PASSPORT,
                    IdentificationType.OFFICIAL_DOCUMENT,
                    IdentificationType.RESIDENCE_CERTIFICATE,
                    IdentificationType.OTHER_DOCUMENT,
                    IdentificationType.NOT_CENSUSED
            };
            for (int tipodni = 0; tipodni < expected.length; tipodni++) {
                int codcli = 7_777_800 + tipodni;
                CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                        .withCodcli(codcli)
                        .withTipodni(tipodni)
                        .build();

                CustomerIdentification id = IdentificationMapper.toDomain(entity, SPANISH_PROJECTION, entity.getCommercial().getTipcli());

                assertThat(id.identificationType())
                        .as("tipodni=%d must project to %s via TipodniColumnTranslator", tipodni, expected[tipodni])
                        .isEqualTo(expected[tipodni]);
            }
        }

        @Test
        @DisplayName("tipodni out of range (7) propagates IllegalStateException from the translator — no silent coercion")
        void toDomain_tipodni_out_of_range_propagates_IllegalStateException() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(7777799)
                    .withTipodni(7)
                    .build();

            org.assertj.core.api.Assertions.assertThatThrownBy(
                            () -> IdentificationMapper.toDomain(entity, SPANISH_PROJECTION, entity.getCommercial().getTipcli()))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("tipodni")
                    .hasMessageContaining("7");
        }

        @Test
        @DisplayName("commercial.tipcli = 'EMP' → personType = LEGAL (bug fix: was hardcoded LEGAL, now derived from column)")
        void toDomain_tipcli_EMP_projects_to_LEGAL() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(7777801)
                    .withTipcli("EMP")
                    .build();

            CustomerIdentification id = IdentificationMapper.toDomain(entity, SPANISH_PROJECTION, entity.getCommercial().getTipcli());

            assertThat(id.personType())
                    .as("Non-'PAR' tipcli collapses to LEGAL via PersonTypeColumnResolver.toDomain")
                    .isEqualTo(PersonType.LEGAL);
        }

        @Test
        @DisplayName("commercial.tipcli = 'PAR' → personType = PHYSICAL (bug fix: was always LEGAL)")
        void toDomain_tipcli_PAR_projects_to_PHYSICAL() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(7777802)
                    .withTipcli("PAR")
                    .build();

            CustomerIdentification id = IdentificationMapper.toDomain(entity, SPANISH_PROJECTION, entity.getCommercial().getTipcli());

            assertThat(id.personType())
                    .as("Mother already defaults tipcli='PAR'; this re-asserts the contract end-to-end via the mapper")
                    .isEqualTo(PersonType.PHYSICAL);
        }

        @Test
        @DisplayName("commercial.tipcli = ' par ' (lowercase + padded) → personType = PHYSICAL (normalization tolerant)")
        void toDomain_tipcli_normalized_projects_to_PHYSICAL() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(7777803)
                    .withTipcli(" par ")
                    .build();

            CustomerIdentification id = IdentificationMapper.toDomain(entity, SPANISH_PROJECTION, entity.getCommercial().getTipcli());

            assertThat(id.personType())
                    .as("PersonTypeColumnResolver.toDomain trims + case-folds before comparing — 'par' / 'PAR' / ' Par ' are equivalent")
                    .isEqualTo(PersonType.PHYSICAL);
        }

        @Test
        @DisplayName("commercial.tipcli empty (DDL NOT NULL default) → personType = LEGAL (defensive, no NPE)")
        void toDomain_tipcli_empty_projects_to_LEGAL() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(7777804)
                    .withTipcli("")
                    .build();

            CustomerIdentification id = IdentificationMapper.toDomain(entity, SPANISH_PROJECTION, entity.getCommercial().getTipcli());

            assertThat(id.personType())
                    .as("Empty tipcli must NOT project to PHYSICAL — only 'PAR' triggers it")
                    .isEqualTo(PersonType.LEGAL);
        }

        @Test
        @DisplayName("Activity is derived from commercial.tipcli through TipcliColumnResolver (no longer hardcoded)")
        void toDomain_activity_is_resolved_by_TipcliColumnResolver_not_hardcoded() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withTipcli("COL")
                    .build();

            CustomerIdentification id = IdentificationMapper.toDomain(entity, SPANISH_PROJECTION, entity.getCommercial().getTipcli());

            assertThat(id.activity().values())
                    .as("After the refactor, Activity is no longer hardcoded — toDomain delegates to TipcliColumnResolver.resolveActivity")
                    .containsExactly("COL");
        }

        @Test
        @DisplayName("commercial.tipcli 'PAR' → activity = 'Particulares' (end-to-end via the resolver)")
        void toDomain_tipcli_PAR_projects_to_activity_Individuals() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withTipcli("PAR")
                    .build();

            CustomerIdentification id = IdentificationMapper.toDomain(entity, SPANISH_PROJECTION, entity.getCommercial().getTipcli());

            assertThat(id.activity().values())
                    .as("Mother already defaults tipcli='PAR' — re-asserted end-to-end through the mapper")
                    .containsExactly("Particulares");
        }

        @Test
        @DisplayName("commercial.tipcli 'DIS' → activity = 'Distribución' (origin of the signature)")
        void toDomain_tipcli_DIS_projects_to_activity_Distribution() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withTipcli("DIS")
                    .build();

            CustomerIdentification id = IdentificationMapper.toDomain(entity, SPANISH_PROJECTION, entity.getCommercial().getTipcli());

            assertThat(id.activity().values())
                    .as("'DIS' originates from CustomerTypeName='Distribución' on the write path — round-trip closes at the domain layer")
                    .containsExactly("Distribución");
        }

        @Test
        @DisplayName("commercial.tipcli 'DIS2' → activity = 'Distribución' (DIS2 = DIS + investment)")
        void toDomain_tipcli_DIS2_projects_to_activity_Distribution() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withTipcli("DIS2")
                    .build();

            CustomerIdentification id = IdentificationMapper.toDomain(entity, SPANISH_PROJECTION, entity.getCommercial().getTipcli());

            assertThat(id.activity().values())
                    .as("'DIS2' is a 'DIS' with the taxInvestment flag — still 'Distribución' at the domain layer")
                    .containsExactly("Distribución");
        }

        @Test
        @DisplayName("empty commercial.tipcli (DDL NOT NULL default) → activity fallback 'Particulares'")
        void toDomain_tipcli_empty_falls_back_to_activity_Individuals() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withTipcli("")
                    .build();

            CustomerIdentification id = IdentificationMapper.toDomain(entity, SPANISH_PROJECTION, entity.getCommercial().getTipcli());

            assertThat(id.activity().values())
                    .as("Empty tipcli must NOT crash — symmetric default mirrors TipcliColumnResolver.resolve return 'PAR'")
                    .containsExactly("Particulares");
        }

        @Test
        @DisplayName("empty nom → null legalName (absence is null, never an empty value object)")
        void toDomain_empty_nom_collapses_to_null_legalName() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withNom("")
                    .build();

            CustomerIdentification id = IdentificationMapper.toDomain(entity, SPANISH_PROJECTION, entity.getCommercial().getTipcli());

            assertThat(id.legalName())
                    .as("a blank nom is absence — the legalName sub-VO is null, not a value object holding ''")
                    .isNull();
        }

        @Test
        @DisplayName("empty nomcom → null tradeName (absence is null, never an empty value object)")
        void toDomain_empty_nomcom_collapses_to_null_tradeName() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withNomcom("")
                    .build();

            CustomerIdentification id = IdentificationMapper.toDomain(entity, SPANISH_PROJECTION, entity.getCommercial().getTipcli());

            assertThat(id.tradeName())
                    .as("a blank nomcom is absence — the tradeName sub-VO is null, not a value object holding ''")
                    .isNull();
        }

        @Test
        @DisplayName("empty regiva → null vatRegime (DDL default = no regime assigned)")
        void toDomain_empty_regiva_collapses_to_null_vatRegime() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withRegiva("")
                    .build();

            CustomerIdentification id = IdentificationMapper.toDomain(entity, SPANISH_PROJECTION, entity.getCommercial().getTipcli());

            assertThat(id.vatRegime()).isNull();
        }

        @Test
        @DisplayName("zero tanirpf → null withholdings (DDL default = no withholding assigned)")
        void toDomain_zero_tanirpf_collapses_to_null_withholdings() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withTanirpf(BigDecimal.ZERO)
                    .build();

            CustomerIdentification id = IdentificationMapper.toDomain(entity, SPANISH_PROJECTION, entity.getCommercial().getTipcli());

            assertThat(id.withholdings()).isNull();
        }

        @Test
        @DisplayName("empty codter → null groupCode (DDL default = standalone customer)")
        void toDomain_empty_codter_collapses_to_null_groupCode() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodter("")
                    .build();

            CustomerIdentification id = IdentificationMapper.toDomain(entity, SPANISH_PROJECTION, entity.getCommercial().getTipcli());

            assertThat(id.groupCode()).isNull();
        }
    }

    @Nested
    @DisplayName("resolveTaxInvestment: String tipcli → boolean (pure function, no entity)")
    class ResolveTaxInvestment {

        @Test
        @DisplayName("tipcli = 'DIS2' → taxInvestment = true (DIS + tax investment)")
        void tipcli_DIS2_returns_true() {
            assertThat(IdentificationMapper.resolveTaxInvestment("DIS2"))
                    .as("'DIS2' is the only marker for taxInvestment = true")
                    .isTrue();
        }

        @Test
        @DisplayName("tipcli = 'DIS' (Distribution without investment) → taxInvestment = false")
        void tipcli_DIS_returns_false() {
            assertThat(IdentificationMapper.resolveTaxInvestment("DIS"))
                    .as("'DIS' is distribution WITHOUT investment — must collapse to false")
                    .isFalse();
        }

        @Test
        @DisplayName("tipcli = 'PAR' (Individuals default) → taxInvestment = false")
        void tipcli_PAR_returns_false() {
            assertThat(IdentificationMapper.resolveTaxInvestment("PAR")).isFalse();
        }

        @Test
        @DisplayName("tipcli = '' (DDL NOT NULL default) → taxInvestment = false (boundary)")
        void tipcli_empty_returns_false() {
            assertThat(IdentificationMapper.resolveTaxInvestment(""))
                    .as("DDL NOT NULL default '' for tipcli must NOT be confused with 'DIS2'")
                    .isFalse();
        }

        @Test
        @DisplayName("tipcli null (defensive) → taxInvestment = false (no NPE)")
        void tipcli_null_returns_false() {
            assertThat(IdentificationMapper.resolveTaxInvestment(null))
                    .as("Constant-on-left equals(...) must tolerate null — no NPE, no false positive")
                    .isFalse();
        }
    }

    // --------------------------------------------------------------------
    // IdentificationVOBuilder: minimal harness for constructing a
    // CustomerIdentification with one field overridden at a time. Keeps
    // every @Test above focused on the single behavior under test.
    // --------------------------------------------------------------------

    private static IdentificationVOBuilder identificationBuilder() {
        return new IdentificationVOBuilder();
    }

    private static boolean hasField(Object target, String fieldName) {
        return Arrays.stream(target.getClass().getDeclaredFields())
                .anyMatch(f -> fieldName.equals(f.getName()));
    }

    private static final class IdentificationVOBuilder {
        private Code code = Code.create(1001);
        private Country country = Country.create("ES", "España");
        private ResidenceType residenceType = ResidenceType.SPAIN;
        private VatNumber vatNumber = VatNumber.create(country.code(), "B12345678");
        private IdentificationType identificationType = IdentificationType.NIF_CIF_NIE;
        private PersonType personType = PersonType.LEGAL;
        private VatRegime vatRegime = VatRegime.of("R1");
        private WithholdingRate withholdings = WithholdingRate.of(new BigDecimal("15.00"));
        private boolean taxInvestment = false;
        private LegalName legalName = new LegalName("EMPRESA TEST S.L.");
        private TradeName tradeName = new TradeName("EMPRESA TEST");
        private Activity activity = Activity.create(List.of("EMPP"));
        private GroupCode groupCode = null;

        IdentificationVOBuilder withCode(Code code) { this.code = code; return this; }
        IdentificationVOBuilder withCountry(Country country) {
            this.country = country;
            this.vatNumber = VatNumber.create(country.code(), "B12345678");
            return this;
        }
        IdentificationVOBuilder withResidenceType(ResidenceType rt) { this.residenceType = rt; return this; }
        IdentificationVOBuilder withVatNumber(VatNumber vn) { this.vatNumber = vn; return this; }
        IdentificationVOBuilder withIdentificationType(IdentificationType it) { this.identificationType = it; return this; }
        IdentificationVOBuilder withPersonType(PersonType pt) { this.personType = pt; return this; }
        IdentificationVOBuilder withVatRegime(VatRegime vr) { this.vatRegime = vr; return this; }
        IdentificationVOBuilder withWithholdings(WithholdingRate w) { this.withholdings = w; return this; }
        IdentificationVOBuilder withTaxInvestment(boolean ti) { this.taxInvestment = ti; return this; }
        IdentificationVOBuilder withLegalName(LegalName ln) { this.legalName = ln; return this; }
        IdentificationVOBuilder withTradeName(TradeName tn) { this.tradeName = tn; return this; }
        IdentificationVOBuilder withActivity(Activity a) { this.activity = a; return this; }
        IdentificationVOBuilder withGroupCode(GroupCode gc) { this.groupCode = gc; return this; }

        CustomerIdentification build() {
            return CustomerIdentification.create(
                    code, country, residenceType, vatNumber,
                    identificationType, personType, vatRegime, withholdings,
                    taxInvestment, legalName, tradeName, activity, groupCode);
        }
    }
}