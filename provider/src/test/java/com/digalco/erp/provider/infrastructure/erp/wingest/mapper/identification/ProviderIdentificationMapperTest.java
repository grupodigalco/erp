package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.identification;

import com.digalco.erp.provider.domain.valueobjects.ProviderIdentification;
import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntity;
import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntityMother;
import com.digalco.erp.provider.testutil.Provider3366;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.identity.IdentificationType;
import com.digalco.erp.shared.domain.valueobjects.name.LegalName;
import com.digalco.erp.shared.domain.valueobjects.person.PersonType;
import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;
import com.digalco.erp.shared.domain.valueobjects.identity.VatNumber;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import com.digalco.erp.shared.domain.valueobjects.tax.FinancialExpenseRate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("ProviderIdentificationMapper (apply path + read path + country resolution)")
class ProviderIdentificationMapperTest {

    private static final int NOM_MAX = 100;
    private static final PostalCodeProjection SPANISH_PROJECTION =
            new PostalCodeProjection("15010", "A Coruña", "A Coruña", "España", "ES");
    private static final PostalCodeProjection PORTUGUESE_PROJECTION =
            new PostalCodeProjection("4000-001", "Porto", "Porto", "Portugal", "PT");

    // ====================================================================
    // toEntity — ProviderIdentification VO → ProviderEntityIdentification
    //
    // The mapper writes 7 columns (nom, cif, tipodni, tipivacl2, tipiva,
    // regiva, tangasfin) and leaves 4 to the entity constructor (tanirpf,
    // irpfbastot, gfinbastot, codter — all at project-rule DDL defaults).
    // ====================================================================

    @Nested
    @DisplayName("toEntity: apply path — ProviderIdentification VO → Wingest identification columns")
    class ToEntity {

        @Test
        @DisplayName("Happy path ES: every identified column receives its projected value")
        void toEntity_happyPath_ES_writes_every_identified_column() {
            Country es = Country.create("ES", "España");
            ProviderIdentification id = aValidIdentification(es, ResidenceType.SPAIN, "B12345678");

            ProviderEntity entity = new ProviderEntity();
            ProviderIdentificationMapper.toEntity(entity, id);

            var w = entity.getIdentification();
            assertThat(entity.getCodpro()).isEqualTo(1001);
            assertThat(w.getNom()).isEqualTo("EMPRESA TEST S.L.");
            assertThat(w.getCif()).isEqualTo("B12345678");
            assertThat(w.getTipodni())
                    .as("NIF_CIF_NIE → tipodni 0 (mirrors TipodniColumnTranslator)")
                    .isEqualTo(0);
            assertThat(w.getTipivacl2())
                    .as("SPAIN → tipivacl2 1 (mirrors ResidenceTypeColumnTranslator)")
                    .isEqualTo(1);
            assertThat(w.getTipiva())
                    .as("R1 → tipiva 'M' (default fallback on VatRegimeColumnTranslator)")
                    .isEqualTo("M");
            assertThat(w.getRegiva())
                    .as("R1 → regiva 'R1' (projected verbatim)")
                    .isEqualTo("R1");
            assertThat(w.getTangasfin())
                    .isEqualByComparingTo(new BigDecimal("3.50"));
        }

        @Test
        @DisplayName("Canonical DE provider (3366): cif 'DE146349520', tipodni 1, tipivacl2 2, tipiva 'M', regiva ''")
        void toEntity_canonical_de_provider_writes_the_seeded_identification_columns() {
            Country de = Country.create(Provider3366.COUNTRY_CODE, Provider3366.COUNTRY_NAME);
            ProviderIdentification id = identificationBuilder()
                    .withCountry(de)
                    .withResidenceType(ResidenceType.EU)
                    .withVatNumber(VatNumber.create(de.code(), Provider3366.VAT_NUMBER))
                    .withIdentificationType(IdentificationType.NIF_IVA)
                    .withVatRegime(null)
                    .withFinancialExpenseRate(FinancialExpenseRate.of(BigDecimal.ZERO))
                    .build();

            ProviderEntity entity = new ProviderEntity();
            ProviderIdentificationMapper.toEntity(entity, id);

            assertThat(entity.getIdentification().getCif()).isEqualTo(Provider3366.CIF_COLUMN);
            assertThat(entity.getIdentification().getTipodni())
                    .as("NIF_IVA → tipodni 1")
                    .isEqualTo(1);
            assertThat(entity.getIdentification().getTipivacl2())
                    .as("EU → tipivacl2 2")
                    .isEqualTo(2);
            assertThat(entity.getIdentification().getTipiva())
                    .as("an absent VAT regime → tipiva 'M'")
                    .isEqualTo("M");
            assertThat(entity.getIdentification().getRegiva())
                    .as("an absent VAT regime leaves REGIVA empty")
                    .isEqualTo("");
            assertThat(entity.getIdentification().getTangasfin())
                    .isEqualByComparingTo(BigDecimal.ZERO);
        }

        @Test
        @DisplayName("legalName over 100 chars → nom truncated to NOM_MAX = 100 (DDL varchar(100))")
        void toEntity_legalName_over_100_chars_truncates_nom() {
            String longName = "X".repeat(150);
            ProviderIdentification id = identificationBuilder()
                    .withLegalName(new LegalName(longName))
                    .build();

            ProviderEntity entity = new ProviderEntity();
            ProviderIdentificationMapper.toEntity(entity, id);

            assertThat(entity.getIdentification().getNom())
                    .hasSize(NOM_MAX)
                    .isEqualTo(longName.substring(0, NOM_MAX));
        }

        @Test
        @DisplayName("PT customer → cif prefixed with 'PT' (delegates to CifColumnTranslator)")
        void toEntity_pt_customer_prefixes_cif() {
            Country pt = Country.create("PT", "Portugal");
            ProviderIdentification id = identificationBuilder()
                    .withCountry(pt)
                    .withVatNumber(VatNumber.create(pt.code(), "123456789"))
                    .withResidenceType(ResidenceType.EU)
                    .build();

            ProviderEntity entity = new ProviderEntity();
            ProviderIdentificationMapper.toEntity(entity, id);

            assertThat(entity.getIdentification().getCif())
                    .as("PT customer must prefix the cif with 'PT' + vat verbatim (alpha-2 prefix)")
                    .isEqualTo("PT123456789");
        }

        @Test
        @DisplayName("IT customer → cif prefixed with 'IT' (delegates to CifColumnTranslator)")
        void toEntity_it_customer_prefixes_cif() {
            Country it = Country.create("IT", "Italia");
            ProviderIdentification id = identificationBuilder()
                    .withCountry(it)
                    .withVatNumber(VatNumber.create(it.code(), "12345678901"))
                    .withResidenceType(ResidenceType.EU)
                    .build();

            ProviderEntity entity = new ProviderEntity();
            ProviderIdentificationMapper.toEntity(entity, id);

            assertThat(entity.getIdentification().getCif())
                    .isEqualTo("IT12345678901");
        }

        @Test
        @DisplayName("Every IdentificationType projects to tipodni via TipodniColumnTranslator")
        void toEntity_every_identificationType_delegates_to_tipodni_translator() {
            int[] expected = {0, 1, 2, 3, 4, 5, 6};
            IdentificationType[] types = IdentificationType.values();
            for (int i = 0; i < types.length; i++) {
                ProviderIdentification id = identificationBuilder()
                        .withIdentificationType(types[i])
                        .build();
                ProviderEntity entity = new ProviderEntity();
                ProviderIdentificationMapper.toEntity(entity, id);

                assertThat(entity.getIdentification().getTipodni())
                        .as("IdentificationType.%s must project to tipodni=%d", types[i], expected[i])
                        .isEqualTo(expected[i]);
            }
        }

        @Test
        @DisplayName("Every ResidenceType projects to tipivacl2 via ResidenceTypeColumnTranslator")
        void toEntity_every_residenceType_delegates_to_residenceType_translator() {
            int[] expected = {1, 2, 3, 4};
            ResidenceType[] types = ResidenceType.values();
            for (int i = 0; i < types.length; i++) {
                ProviderIdentification id = identificationBuilder()
                        .withResidenceType(types[i])
                        .build();
                ProviderEntity entity = new ProviderEntity();
                ProviderIdentificationMapper.toEntity(entity, id);

                assertThat(entity.getIdentification().getTipivacl2())
                        .as("ResidenceType.%s must project to tipivacl2=%d", types[i], expected[i])
                        .isEqualTo(expected[i]);
            }
        }

        @Test
        @DisplayName("VatRegime 'R2' (intra-community) → tipiva 'D' (delegates to VatRegimeColumnTranslator)")
        void toEntity_vatRegime_R2_writes_tipiva_D() {
            ProviderIdentification id = identificationBuilder()
                    .withVatRegime(VatRegime.of("R2"))
                    .build();

            ProviderEntity entity = new ProviderEntity();
            ProviderIdentificationMapper.toEntity(entity, id);

            assertThat(entity.getIdentification().getTipiva()).isEqualTo("D");
        }

        @Test
        @DisplayName("VatRegime 'R3' (exempt) → tipiva 'E'")
        void toEntity_vatRegime_R3_writes_tipiva_E() {
            ProviderIdentification id = identificationBuilder()
                    .withVatRegime(VatRegime.of("R3"))
                    .build();

            ProviderEntity entity = new ProviderEntity();
            ProviderIdentificationMapper.toEntity(entity, id);

            assertThat(entity.getIdentification().getTipiva()).isEqualTo("E");
        }

        @Test
        @DisplayName("VatRegime 'R1' → tipiva 'M' (default fallback)")
        void toEntity_vatRegime_R1_writes_tipiva_M() {
            ProviderIdentification id = identificationBuilder()
                    .withVatRegime(VatRegime.of("R1"))
                    .build();

            ProviderEntity entity = new ProviderEntity();
            ProviderIdentificationMapper.toEntity(entity, id);

            assertThat(entity.getIdentification().getTipiva()).isEqualTo("M");
        }

        @Test
        @DisplayName("null vatRegime → tipiva 'M' (DDL DEFAULT — defensive collapse)")
        void toEntity_null_vatRegime_collapses_to_tipiva_M() {
            ProviderIdentification id = identificationBuilder()
                    .withVatRegime(null)
                    .build();

            ProviderEntity entity = new ProviderEntity();
            ProviderIdentificationMapper.toEntity(entity, id);

            assertThat(entity.getIdentification().getTipiva())
                    .as("null vatRegime must collapse to tipiva='M' (DDL DEFAULT)")
                    .isEqualTo("M");
        }

        @Test
        @DisplayName("VatRegime 'R1' → regiva 'R1' (projected verbatim when present)")
        void toEntity_vatRegime_R1_writes_regiva_R1() {
            ProviderIdentification id = identificationBuilder()
                    .withVatRegime(VatRegime.of("R1"))
                    .build();

            ProviderEntity entity = new ProviderEntity();
            ProviderIdentificationMapper.toEntity(entity, id);

            assertThat(entity.getIdentification().getRegiva()).isEqualTo("R1");
        }

        @Test
        @DisplayName("null vatRegime → regiva on entity is NOT overwritten (preserves the column value)")
        void toEntity_null_vatRegime_preserves_entity_regiva() {
            ProviderIdentification id = identificationBuilder()
                    .withVatRegime(null)
                    .build();
            ProviderEntity entity = new ProviderEntity();
            entity.getIdentification().setRegiva("ZZ");

            ProviderIdentificationMapper.toEntity(entity, id);

            assertThat(entity.getIdentification().getRegiva())
                    .as("A null VatRegime must NOT overwrite the persisted REGIVA column")
                    .isEqualTo("ZZ");
        }

        @Test
        @DisplayName("FinancialExpenseRate 3.50 → tangasfin 3.50 (projected verbatim)")
        void toEntity_financialExpenseRate_350_writes_tangasfin_350() {
            ProviderIdentification id = identificationBuilder()
                    .withFinancialExpenseRate(FinancialExpenseRate.of(new BigDecimal("3.50")))
                    .build();

            ProviderEntity entity = new ProviderEntity();
            ProviderIdentificationMapper.toEntity(entity, id);

            assertThat(entity.getIdentification().getTangasfin())
                    .isEqualByComparingTo(new BigDecimal("3.50"));
        }

        @Test
        @DisplayName("null financialExpenseRate → tangasfin on entity is NOT overwritten (preserves the column value)")
        void toEntity_null_financialExpenseRate_preserves_entity_tangasfin() {
            ProviderIdentification id = identificationBuilder()
                    .withFinancialExpenseRate(null)
                    .build();
            ProviderEntity entity = new ProviderEntity();
            entity.getIdentification().setTangasfin(new BigDecimal("99.99"));

            ProviderIdentificationMapper.toEntity(entity, id);

            assertThat(entity.getIdentification().getTangasfin())
                    .as("A null FinancialExpenseRate must NOT overwrite the persisted TANGASFIN column")
                    .isEqualByComparingTo(new BigDecimal("99.99"));
        }

        @Test
        @DisplayName("tanirpf stays at constructor default ZERO (mapper does not touch — no domain source)")
        void toEntity_tanirpf_stays_at_constructor_default() {
            ProviderIdentification id = aValidIdentification(
                    Country.create("ES", "España"), ResidenceType.SPAIN, "B12345678");

            ProviderEntity entity = new ProviderEntity();
            ProviderIdentificationMapper.toEntity(entity, id);

            assertThat(entity.getIdentification().getTanirpf())
                    .as("tanirpf has no domain source in provider — stays at the entity's constructor default ZERO")
                    .isEqualByComparingTo(BigDecimal.ZERO);
        }

        @Test
        @DisplayName("irpfbastot stays at 1 and gfinbastot stays at 1 (project rule — mapper does not touch)")
        void toEntity_irpfbastot_and_gfinbastot_stay_at_constructor_default() {
            ProviderIdentification id = aValidIdentification(
                    Country.create("ES", "España"), ResidenceType.SPAIN, "B12345678");

            ProviderEntity entity = new ProviderEntity();
            ProviderIdentificationMapper.toEntity(entity, id);

            assertThat(entity.getIdentification().getIrpfbastot())
                    .as("irpfbastot has no domain source — stays at the entity's constructor default 1 (project rule)")
                    .isEqualTo(1);
            assertThat(entity.getIdentification().getGfinbastot())
                    .as("gfinbastot has no domain source — stays at the entity's constructor default 1 (project rule)")
                    .isEqualTo(1);
        }

        @Test
        @DisplayName("codter stays at constructor default '' (no GroupCode VO in provider — mapper does not touch)")
        void toEntity_codter_stays_at_constructor_default() {
            ProviderIdentification id = aValidIdentification(
                    Country.create("ES", "España"), ResidenceType.SPAIN, "B12345678");

            ProviderEntity entity = new ProviderEntity();
            ProviderIdentificationMapper.toEntity(entity, id);

            assertThat(entity.getIdentification().getCodter())
                    .as("codter has no domain source — stays at the entity's constructor default ''")
                    .isEqualTo("");
        }
    }

    // ====================================================================
    // toDomain — Wingest identification columns → ProviderIdentification VO
    //
    // The mapper uses the bypass canonical (new ...) for legacy tolerance
    // (ADR-007). tipodni/tipivacl2/regiva/tangasfin cross through their
    // per-field translators; cif is decoded against the country resolved
    // from the PostalCodeProjection (or the entity's tipivacl2 fallback).
    // ====================================================================

    @Nested
    @DisplayName("toDomain: read path — Wingest identification columns → ProviderIdentification VO")
    class ToDomain {

        @Test
        @DisplayName("Full entity + ES projection: round-trips into a complete ProviderIdentification")
        void toDomain_full_entity_with_ES_projection_round_trips_complete() {
            ProviderEntity entity = baseEntity(7777771);
            entity.getIdentification().setNom("DEFAULT NOMBRE S.L.");
            entity.getIdentification().setCif("B12345678");
            entity.getIdentification().setTipodni(0);
            entity.getIdentification().setTipivacl2(1);
            entity.getIdentification().setTipiva("M");
            entity.getIdentification().setRegiva("R1");
            entity.getIdentification().setTangasfin(new BigDecimal("3.50"));

            ProviderIdentification id = ProviderIdentificationMapper.toDomain(entity, SPANISH_PROJECTION);

            assertThat(id.code().value()).isEqualTo(7777771);
            assertThat(id.country().code().value()).isEqualTo("ES");
            assertThat(id.country().name()).isEqualTo("España");
            assertThat(id.residenceType()).isEqualTo(ResidenceType.SPAIN);
            assertThat(id.vatNumber().value()).isEqualTo("B12345678");
            assertThat(id.identificationType())
                    .as("tipodni=0 → NIF_CIF_NIE (mirrors TipodniColumnTranslator.toDomain)")
                    .isEqualTo(IdentificationType.NIF_CIF_NIE);
            assertThat(id.personType())
                    .as("No DDL column for personType on provider — read path hardcoded to LEGAL (placeholder)")
                    .isEqualTo(PersonType.LEGAL);
            assertThat(id.vatRegime()).isNotNull();
            assertThat(id.vatRegime().code()).isEqualTo("R1");
            assertThat(id.financialExpenseRate()).isNotNull();
            assertThat(id.financialExpenseRate().value())
                    .isEqualByComparingTo(new BigDecimal("3.50"));
            assertThat(id.taxInvestment())
                    .as("No DDL column for taxInvestment on provider — read path hardcoded to false (placeholder)")
                    .isFalse();
            assertThat(id.legalName().value()).isEqualTo("DEFAULT NOMBRE S.L.");
            assertThat(id.tradeName())
                    .as("No DDL column for tradeName on provider — absence is null on the read path, never an empty value object")
                    .isNull();
        }

        @Test
        @DisplayName("Canonical DE row: the DE projection yields country DE and the vat without the prefix")
        void toDomain_canonical_de_row_strips_the_prefix() {
            ProviderEntity entity = ProviderEntityMother.chgMeridianAg().build();

            ProviderIdentification id = ProviderIdentificationMapper.toDomain(entity, Provider3366.POPULATION);

            assertThat(id.country().code().value()).isEqualTo(Provider3366.COUNTRY_CODE);
            assertThat(id.country().name()).isEqualTo(Provider3366.COUNTRY_NAME);
            assertThat(id.vatNumber().value()).isEqualTo(Provider3366.VAT_NUMBER);
            assertThat(id.residenceType()).isEqualTo(ResidenceType.EU);
            assertThat(id.identificationType()).isEqualTo(IdentificationType.NIF_IVA);
            assertThat(id.vatRegime())
                    .as("an empty REGIVA means no VAT regime assigned")
                    .isNull();
            assertThat(id.financialExpenseRate())
                    .as("a zero TANGASFIN means no financial expense rate assigned")
                    .isNull();
        }

        @Test
        @DisplayName("tipodni out of range (7) propagates IllegalStateException from the translator — no silent coercion")
        void toDomain_tipodni_out_of_range_propagates_IllegalStateException() {
            ProviderEntity entity = baseEntity(7777799);
            entity.getIdentification().setTipodni(7);

            assertThatThrownBy(() -> ProviderIdentificationMapper.toDomain(entity, SPANISH_PROJECTION))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("tipodni")
                    .hasMessageContaining("7");
        }

        @Test
        @DisplayName("Every persisted tipodni (0..6) projects to its corresponding IdentificationType")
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
                int codpro = 7_777_800 + tipodni;
                ProviderEntity entity = baseEntity(codpro);
                entity.getIdentification().setTipodni(tipodni);

                ProviderIdentification id = ProviderIdentificationMapper.toDomain(entity, SPANISH_PROJECTION);

                assertThat(id.identificationType())
                        .as("tipodni=%d must project to %s via TipodniColumnTranslator", tipodni, expected[tipodni])
                        .isEqualTo(expected[tipodni]);
            }
        }

        @Test
        @DisplayName("Every persisted tipivacl2 (1..4) projects to its corresponding ResidenceType")
        void toDomain_every_tipivacl2_value_projects_to_corresponding_residenceType() {
            ResidenceType[] expected = {
                    ResidenceType.SPAIN,
                    ResidenceType.EU,
                    ResidenceType.NON_EU,
                    ResidenceType.CANARY_ISLANDS
            };
            int[] tipivacl2Values = {1, 2, 3, 4};
            for (int i = 0; i < tipivacl2Values.length; i++) {
                int codpro = 7_777_900 + i;
                ProviderEntity entity = baseEntity(codpro);
                entity.getIdentification().setTipivacl2(tipivacl2Values[i]);

                ProviderIdentification id = ProviderIdentificationMapper.toDomain(entity, SPANISH_PROJECTION);

                assertThat(id.residenceType())
                        .as("tipivacl2=%d must project to %s", tipivacl2Values[i], expected[i])
                        .isEqualTo(expected[i]);
            }
        }

        @Test
        @DisplayName("null tipivacl2 → ResidenceType.SPAIN (defensive — no NPE)")
        void toDomain_null_tipivacl2_collapses_to_SPAIN() {
            ProviderEntity entity = baseEntity(7777800);
            entity.getIdentification().setTipivacl2(null);

            ProviderIdentification id = ProviderIdentificationMapper.toDomain(entity, SPANISH_PROJECTION);

            assertThat(id.residenceType())
                    .as("null tipivacl2 must collapse to SPAIN (DDL DEFAULT placeholder)")
                    .isEqualTo(ResidenceType.SPAIN);
        }

        @Test
        @DisplayName("empty regiva → null vatRegime (DDL default = no regime assigned)")
        void toDomain_empty_regiva_collapses_to_null_vatRegime() {
            ProviderEntity entity = baseEntity(7777801);
            entity.getIdentification().setRegiva("");

            ProviderIdentification id = ProviderIdentificationMapper.toDomain(entity, SPANISH_PROJECTION);

            assertThat(id.vatRegime()).isNull();
        }

        @Test
        @DisplayName("zero tangasfin → null financialExpenseRate (DDL default = no rate assigned)")
        void toDomain_zero_tangasfin_collapses_to_null_financialExpenseRate() {
            ProviderEntity entity = baseEntity(7777802);
            entity.getIdentification().setTangasfin(BigDecimal.ZERO);

            ProviderIdentification id = ProviderIdentificationMapper.toDomain(entity, SPANISH_PROJECTION);

            assertThat(id.financialExpenseRate()).isNull();
        }

        @Test
        @DisplayName("null tangasfin → null financialExpenseRate (defensive — no NPE)")
        void toDomain_null_tangasfin_collapses_to_null_financialExpenseRate() {
            ProviderEntity entity = baseEntity(7777803);
            entity.getIdentification().setTangasfin(null);

            ProviderIdentification id = ProviderIdentificationMapper.toDomain(entity, SPANISH_PROJECTION);

            assertThat(id.financialExpenseRate()).isNull();
        }

        @Test
        @DisplayName("ES cif 'B12345678' round-trips to VatNumber with value 'B12345678' (no prefix)")
        void toDomain_es_cif_round_trips_to_vat_verbatim() {
            ProviderEntity entity = baseEntity(7777804);
            entity.getIdentification().setCif("B12345678");
            entity.getIdentification().setTipivacl2(1);

            ProviderIdentification id = ProviderIdentificationMapper.toDomain(entity, SPANISH_PROJECTION);

            assertThat(id.vatNumber().value())
                    .as("ES cif must round-trip verbatim — no alpha-2 prefix to strip")
                    .isEqualTo("B12345678");
        }

        @Test
        @DisplayName("PT cif 'PT123456789' + PT projection → vatNumber value '123456789' (prefix stripped)")
        void toDomain_pt_cif_with_prefix_strips_to_vat() {
            ProviderEntity entity = baseEntity(7777805);
            entity.getIdentification().setCif("PT123456789");
            entity.getIdentification().setTipivacl2(2);

            ProviderIdentification id = ProviderIdentificationMapper.toDomain(entity, PORTUGUESE_PROJECTION);

            assertThat(id.vatNumber().value())
                    .as("PT cif with the 'PT' prefix must strip the alpha-2 prefix on the read path")
                    .isEqualTo("123456789");
        }

        @Test
        @DisplayName("null cif → vatNumber with empty value (legacy tolerance)")
        void toDomain_null_cif_collapses_to_empty_vat() {
            ProviderEntity entity = baseEntity(7777806);
            entity.getIdentification().setCif(null);
            entity.getIdentification().setTipivacl2(1);

            ProviderIdentification id = ProviderIdentificationMapper.toDomain(entity, SPANISH_PROJECTION);

            assertThat(id.vatNumber().value()).isEqualTo("");
        }

        @Test
        @DisplayName("empty nom → null legalName (absence is null, never an empty value object)")
        void toDomain_empty_nom_collapses_to_null_legalName() {
            ProviderEntity entity = baseEntity(7777807);
            entity.getIdentification().setNom("");

            ProviderIdentification id = ProviderIdentificationMapper.toDomain(entity, SPANISH_PROJECTION);

            assertThat(id.legalName())
                    .as("a blank nom is absence — the legalName sub-VO is null, not a value object holding ''")
                    .isNull();
        }

        @Test
        @DisplayName("With PT projection: country comes from the projection (alpha-2 'PT', name 'Portugal')")
        void toDomain_with_PT_projection_uses_projection_country() {
            ProviderEntity entity = baseEntity(7777808);
            entity.getIdentification().setCif("PT123456789");
            entity.getIdentification().setTipivacl2(2);

            ProviderIdentification id = ProviderIdentificationMapper.toDomain(entity, PORTUGUESE_PROJECTION);

            assertThat(id.country().code().value()).isEqualTo("PT");
            assertThat(id.country().name()).isEqualTo("Portugal");
        }
    }

    // --------------------------------------------------------------------
    // Builders
    // --------------------------------------------------------------------

    private static ProviderIdentificationVOBuilder identificationBuilder() {
        return new ProviderIdentificationVOBuilder();
    }

    private static ProviderIdentification aValidIdentification(
            Country country, ResidenceType residenceType, String vatValue) {
        return identificationBuilder()
                .withCountry(country)
                .withResidenceType(residenceType)
                .withVatNumber(VatNumber.create(country.code(), vatValue))
                .build();
    }

    private static ProviderEntity baseEntity(int codpro) {
        ProviderEntity entity = new ProviderEntity();
        entity.setCodpro(codpro);
        return entity;
    }

    private static final class ProviderIdentificationVOBuilder {
        private Code code = Code.create(1001);
        private Country country = Country.create("ES", "España");
        private ResidenceType residenceType = ResidenceType.SPAIN;
        private VatNumber vatNumber = VatNumber.create(country.code(), "B12345678");
        private IdentificationType identificationType = IdentificationType.NIF_CIF_NIE;
        private PersonType personType = PersonType.LEGAL;
        private VatRegime vatRegime = VatRegime.of("R1");
        private FinancialExpenseRate financialExpenseRate = FinancialExpenseRate.of(new BigDecimal("3.50"));
        private boolean taxInvestment = false;
        private LegalName legalName = new LegalName("EMPRESA TEST S.L.");
        private TradeName tradeName = new TradeName("EMPRESA TEST");

        ProviderIdentificationVOBuilder withCode(Code code) { this.code = code; return this; }
        ProviderIdentificationVOBuilder withCountry(Country country) {
            this.country = country;
            return this;
        }
        ProviderIdentificationVOBuilder withResidenceType(ResidenceType rt) { this.residenceType = rt; return this; }
        ProviderIdentificationVOBuilder withVatNumber(VatNumber vn) { this.vatNumber = vn; return this; }
        ProviderIdentificationVOBuilder withIdentificationType(IdentificationType it) { this.identificationType = it; return this; }
        ProviderIdentificationVOBuilder withPersonType(PersonType pt) { this.personType = pt; return this; }
        ProviderIdentificationVOBuilder withVatRegime(VatRegime vr) { this.vatRegime = vr; return this; }
        ProviderIdentificationVOBuilder withFinancialExpenseRate(FinancialExpenseRate fer) { this.financialExpenseRate = fer; return this; }
        ProviderIdentificationVOBuilder withTaxInvestment(boolean ti) { this.taxInvestment = ti; return this; }
        ProviderIdentificationVOBuilder withLegalName(LegalName ln) { this.legalName = ln; return this; }
        ProviderIdentificationVOBuilder withTradeName(TradeName tn) { this.tradeName = tn; return this; }

        ProviderIdentification build() {
            return ProviderIdentification.create(
                    code, country, residenceType, vatNumber,
                    identificationType, personType, vatRegime, financialExpenseRate,
                    taxInvestment, legalName, tradeName);
        }
    }
}
