package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.address;

import com.digalco.erp.provider.domain.entities.Provider;
import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntity;
import com.digalco.erp.provider.infrastructure.erp.wingest.testutil.ProviderMother;
import com.digalco.erp.provider.testutil.Provider3366;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.domain.valueobjects.address.Address;
import com.digalco.erp.shared.domain.valueobjects.address.City;
import com.digalco.erp.shared.domain.valueobjects.address.PostalCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ProviderAddressMapper (cal1 street build + cal2 truncation + codpos from projection + usuprop composition)")
class ProviderAddressMapperTest {

    private static final int CAL1_MAX = 100;
    private static final int CAL2_MAX = 100;

    private static final PostalCodeProjection SPANISH_PROJECTION =
            new PostalCodeProjection("15010", "A Coruña", "A Coruña", "España", "ES");

    // ====================================================================
    // toEntity — Address VO + PostalCodeProjection → ProviderEntityAddress
    //
    // The method composes:
    //   - call1 ← ProviderAddressFormatter.formatStreet(streetType, streetName, streetNumber, floor, apartment)
    //   - call2 ← MappingUtils.truncate(address.city().value(), CAL2_MAX=100)
    //   - codpos ← projection.postalCode() (not address.postalCode()) — falls back to address.postalCode() only if projection is null
    //   - usuprop ← ProviderUsupropFormatter.format(legalName, call1, postalCode, city, projection)
    // address == null is a no-op (no NPE, no silent write).
    // ====================================================================

    @Nested
    @DisplayName("toEntity: address VO + projection → Wingest address columns")
    class ToEntity {

        @Test
        @DisplayName("With projection: call1 is the formatted street; call2 is the truncated city; codpos is the projection codpos (not the address postalCode)")
        void toEntity_with_projection_writes_call1_call2_codpos_usuprop() {
            Address address = aValidAddress("Madrid", "99999");
            ProviderEntity entity = new ProviderEntity();
            // The root mapper sets the identification's nom BEFORE the address,
            // so the usuprop line 1 can read it. Mirror that ordering here.
            entity.getIdentification().setNom("EMPRESA TEST S.L.");

            ProviderAddressMapper.toEntity(entity, address, SPANISH_PROJECTION);

            assertThat(entity.getAddress().getCall1())
                    .as("call1 is the ProviderAddressFormatter formatStreet output — type + name + number composed")
                    .isEqualTo("CL Real 6");
            assertThat(entity.getAddress().getCall2())
                    .as("call2 mirrors address.city().value() — truncated to CAL2_MAX=100")
                    .isEqualTo("Madrid");
            assertThat(entity.getAddress().getCodpos())
                    .as("codpos mirrors the projection.postalCode() — NOT address.postalCode() (projection is the source of truth)")
                    .isEqualTo("15010");
            assertThat(entity.getAddress().getUsuprop())
                    .as("usuprop is the 4-line composition (legalName + call1 + postalCode city + projection province (country))")
                    .isEqualTo("EMPRESA TEST S.L.\nCL Real 6\n99999 Madrid\nA Coruña (España)");
        }

        @Test
        @DisplayName("Without projection: codpos falls back to address.postalCode().value()")
        void toEntity_without_projection_falls_back_to_address_postalCode() {
            Address address = aValidAddress("Madrid", "28013");
            ProviderEntity entity = new ProviderEntity();
            entity.getIdentification().setNom("EMPRESA TEST S.L.");

            ProviderAddressMapper.toEntity(entity, address, null);

            assertThat(entity.getAddress().getCodpos())
                    .as("Without projection, codpos falls back to address.postalCode().value() (legacy tolerance)")
                    .isEqualTo("28013");
            assertThat(entity.getAddress().getCall2()).isEqualTo("Madrid");
            assertThat(entity.getAddress().getUsuprop())
                    .as("Without projection, line 4 of usuprop collapses to '' (line 3 still has postalCode city)")
                    .isEqualTo("EMPRESA TEST S.L.\nCL Real 6\n28013 Madrid\n");
        }

        @Test
        @DisplayName("address.city() > 100 chars → call2 truncated to CAL2_MAX = 100 (DDL varchar(100) cap)")
        void toEntity_call2_truncated_to_100_chars() {
            String longCity = "C".repeat(CAL2_MAX + 30);
            Address address = aValidAddress(longCity, "28013");
            ProviderEntity entity = new ProviderEntity();

            ProviderAddressMapper.toEntity(entity, address, SPANISH_PROJECTION);

            assertThat(entity.getAddress().getCall2())
                    .hasSize(CAL2_MAX)
                    .isEqualTo(longCity.substring(0, CAL2_MAX));
        }

        @Test
        @DisplayName("long street composition > 100 chars → call1 truncated to CAL1_MAX = 100 (DDL varchar(100) cap)")
        void toEntity_call1_truncated_to_100_chars() {
            String longName = "N".repeat(CAL1_MAX + 30);
            Address address = Address.create(
                    "CL", longName, "1", null, null,
                    "Madrid", "28013", "Madrid", "ES", "España");
            ProviderEntity entity = new ProviderEntity();
            entity.getIdentification().setNom("EMPRESA TEST S.L.");

            ProviderAddressMapper.toEntity(entity, address, SPANISH_PROJECTION);

            assertThat(entity.getAddress().getCall1())
                    .hasSize(CAL1_MAX)
                    .isEqualTo(("CL " + longName + ", 1").substring(0, CAL1_MAX));
        }

        @Test
        @DisplayName("The canonical DE provider writes call1 verbatim and the 4-line seeded usuprop")
        void toEntity_canonical_provider_writes_the_seeded_address_columns() {
            Provider provider = ProviderMother.chgMeridianAg().build();
            ProviderEntity entity = new ProviderEntity();
            // The root mapper sets the identification's nom BEFORE the address,
            // so the usuprop line 1 can read it. Mirror that ordering here.
            entity.getIdentification().setNom(Provider3366.LEGAL_NAME);

            ProviderAddressMapper.toEntity(entity, provider.billingAddress(), Provider3366.POPULATION);

            assertThat(entity.getAddress().getCall1())
                    .as("the real address has no street type and no separate street number")
                    .isEqualTo(Provider3366.STREET);
            assertThat(entity.getAddress().getCodpos()).isEqualTo(Provider3366.POSTAL_CODE);
            assertThat(entity.getAddress().getUsuprop()).isEqualTo(Provider3366.USUPROP);
        }

        @Test
        @DisplayName("address == null is a no-op: call1/call2/codpos/usuprop stay at the entity defaults")
        void toEntity_null_address_is_a_noop() {
            ProviderEntity entity = new ProviderEntity();
            entity.getAddress().setCall1("PRE-EXISTING-CALL1");
            entity.getAddress().setCall2("PRE-EXISTING-CALL2");
            entity.getAddress().setCodpos("99999");
            entity.getAddress().setUsuprop("PRE-EXISTING USUPROP");
            String preCall1 = entity.getAddress().getCall1();
            String preCall2 = entity.getAddress().getCall2();
            String preCodpos = entity.getAddress().getCodpos();
            String preUsuprop = entity.getAddress().getUsuprop();

            ProviderAddressMapper.toEntity(entity, null, SPANISH_PROJECTION);

            assertThat(entity.getAddress().getCall1())
                    .as("call1 must stay on its entity default when address is null")
                    .isEqualTo(preCall1);
            assertThat(entity.getAddress().getCall2())
                    .as("call2 must stay on its entity default when address is null")
                    .isEqualTo(preCall2);
            assertThat(entity.getAddress().getCodpos())
                    .as("codpos must stay on its entity default when address is null — even if projection is present")
                    .isEqualTo(preCodpos);
            assertThat(entity.getAddress().getUsuprop())
                    .as("usuprop must stay on its entity default when address is null")
                    .isEqualTo(preUsuprop);
        }
    }

    // ====================================================================
    // toDomain — read path: ProviderEntityAddress + PostalCodeProjection → Address
    //
    // The method always uses the canonical bypass (ADR-007) to build the
    // sub-VOs (StreetName, City, PostalCode, Province) via
    // MappingUtils.valueObjectOrNull: a blank column is absence (null), a
    // present column yields the VO from its validated factory.
    // The country is resolved
    // from the PostalCodeProjection (when present) or from the entity's
    // tipivacl2/cif combination (inline fallback).
    // ====================================================================

    @Nested
    @DisplayName("toDomain: Wingest address columns + projection → Address")
    class ToDomain {

        @Test
        @DisplayName("With projection: streetName = call1 verbatim; country = projection.countryCode/country (projection wins)")
        void toDomain_with_projection_uses_projection_country_code_and_name() {
            ProviderEntity entity = new ProviderEntity();
            entity.getAddress().setCall1("PZ Mayor, 12, 1º A");
            entity.getAddress().setCall2("Madrid");
            entity.getAddress().setCodpos("28013");
            PostalCodeProjection projection = new PostalCodeProjection(
                    "28013", "Madrid", "Madrid", "España", "ES");

            Address address = ProviderAddressMapper.toDomain(entity, projection);

            assertThat(address.streetName().value())
                    .as("call1 lands in wholeness on streetName (no decomposition)")
                    .isEqualTo("PZ Mayor, 12, 1º A");
            assertThat(address.streetType())
                    .as("streetType stays null on the read path")
                    .isNull();
            assertThat(address.streetNumber())
                    .as("streetNumber stays null on the read path")
                    .isNull();
            assertThat(address.floor())
                    .as("floor stays null on the read path")
                    .isNull();
            assertThat(address.apartment())
                    .as("apartment stays null on the read path")
                    .isNull();
            assertThat(address.city().value())
                    .as("call2 maps to city verbatim")
                    .isEqualTo("Madrid");
            assertThat(address.postalCode().value())
                    .as("codpos maps to postalCode verbatim")
                    .isEqualTo("28013");
            assertThat(address.province().value())
                    .as("province comes from PostalCodeProjection.province() when projection is present")
                    .isEqualTo("Madrid");
            assertThat(address.country().code().value())
                    .as("country code comes from PostalCodeProjection.countryCode()")
                    .isEqualTo("ES");
            assertThat(address.country().name())
                    .as("country name comes from PostalCodeProjection.country()")
                    .isEqualTo("España");
        }

        @Test
        @DisplayName("Without projection: country.code = 'ES' placeholder; country.name = null; province = null")
        void toDomain_without_projection_falls_back_to_ES_placeholder() {
            ProviderEntity entity = new ProviderEntity();
            entity.getAddress().setCall1("CL Sol 5");
            entity.getAddress().setCall2("Barcelona");
            entity.getAddress().setCodpos("08001");

            Address address = ProviderAddressMapper.toDomain(entity, null);

            assertThat(address.streetName().value()).isEqualTo("CL Sol 5");
            assertThat(address.city().value()).isEqualTo("Barcelona");
            assertThat(address.postalCode().value()).isEqualTo("08001");
            assertThat(address.province())
                    .as("Without projection, province stays absent (no entity address.province column on provider)")
                    .isNull();
            assertThat(address.country().code().value())
                    .as("Without projection, country.code is the ES placeholder")
                    .isEqualTo("ES");
            assertThat(address.country().name())
                    .as("Without projection, country.name is null (no entity address.pais column on provider)")
                    .isNull();
        }

        @Test
        @DisplayName("Without projection: a non-Spanish party keeps the country code derived from its Wingest columns")
        void toDomain_without_projection_derives_country_from_wingest_columns() {
            ProviderEntity entity = new ProviderEntity();
            entity.getAddress().setCall1("CL Sol 5");
            entity.getAddress().setCall2("Lisboa");
            entity.getAddress().setCodpos("1000-001");
            entity.getIdentification().setTipivacl2(2);
            entity.getIdentification().setCif("PT123456789");

            Address address = ProviderAddressMapper.toDomain(entity, null);

            assertThat(address.country().code().value())
                    .as("Without projection, the country code comes from the shared Wingest tipivacl2 + cif rule")
                    .isEqualTo("PT");
            assertThat(address.country().name())
                    .as("Without projection, country.name is null (no entity address.pais column on provider)")
                    .isNull();
        }

        @Test
        @DisplayName("Blank address columns build null sub-VOs without throwing (absence is null, never an empty value object)")
        void toDomain_blank_address_columns_build_null_subVOs() {
            ProviderEntity entity = new ProviderEntity();
            entity.getAddress().setCall1("");
            entity.getAddress().setCall2("");
            entity.getAddress().setCodpos("");
            entity.getAddress().setUsuprop("");

            Address address = ProviderAddressMapper.toDomain(entity, null);

            assertThat(address).isNotNull();
            assertThat(address.streetName())
                    .as("blank call1 is absence — the streetName sub-VO is null, not a value object holding ''")
                    .isNull();
            assertThat(address.city())
                    .as("blank call2 is absence — the city sub-VO is null, not a value object holding ''")
                    .isNull();
            assertThat(address.postalCode())
                    .as("blank codpos is absence — the postalCode sub-VO is null, not a value object holding ''")
                    .isNull();
            assertThat(address.province())
                    .as("Without projection, province stays absent (no entity address.province column on provider)")
                    .isNull();
        }
    }

    // --------------------------------------------------------------------
    // Builders
    // --------------------------------------------------------------------

    private static Address aValidAddress(String city, String postalCode) {
        return Address.create(
                "CL", "Real 6", null, null, null,
                city, postalCode, city, "ES", "España");
    }
}
