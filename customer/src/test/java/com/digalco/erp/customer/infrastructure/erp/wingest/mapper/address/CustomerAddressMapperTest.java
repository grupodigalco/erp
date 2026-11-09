package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.address;

import com.digalco.erp.customer.domain.valueobjects.Activity;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.domain.valueobjects.address.Address;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntityAddress;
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
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("CustomerAddressMapper (cal1 street build + cal2/pob/estado/pais truncation + toDomain address reconstruction)")
class CustomerAddressMapperTest {

    private static final int CAL2_MAX = 100;
    private static final int POB_MAX = 50;
    private static final int ESTADO_MAX = 25;
    private static final int PAIS_MAX = 25;

    private static final PostalCodeProjection SPANISH_PROJECTION =
            new PostalCodeProjection("15010", "A Coruña", "A Coruña", "España", "ES");

    // ====================================================================
    // toEntity — address VO → Wingest address columns
    //
    // Composes: cal1 (shared AddressFormatter.formatStreet),
    // cal2 (address.city().value() truncated to 100), codpos (projection.postalCode()
    // when present, otherwise address.postalCode()),
    // and pob/estado/pais ONLY when the PostalCodeProjection is present.
    // usuprop is delegated to the shared UsupropFormatter — its coverage lives in
    // shared's UsupropFormatterTest, not here.
    // ====================================================================

    @Nested
    @DisplayName("toEntity: address VO → Wingest address columns")
    class ToEntity {

        @Test
        @DisplayName("With projection: codpos comes from projection.postalCode() (FK to poblacio); pob/estado/pais come from the projection (verbatim, fits)")
        void toEntity_with_projection_writes_city_province_country_from_projection() {
            Address address = aValidAddress("Madrid", "28013");
            CustomerIdentification identification = aValidIdentification();
            CustomerEntity entity = new CustomerEntity();

            CustomerAddressMapper.toEntity(entity, address, SPANISH_PROJECTION, identification);

            CustomerEntityAddress w = entity.getAddress();
            assertThat(w.getCal2())
                    .as("cal2 mirrors address.city().value() — not the projection's city (different sources)")
                    .isEqualTo("Madrid");
            assertThat(w.getCodpos())
                    .as("codpos mirrors projection.postalCode() — the projection IS the source of truth, NOT address.postalCode() (FK to poblacio)")
                    .isEqualTo("15010");
            assertThat(w.getPob())
                    .as("pob comes from projection.city() when projection is present")
                    .isEqualTo("A Coruña");
            assertThat(w.getEstado())
                    .as("estado comes from projection.province() when projection is present")
                    .isEqualTo("A Coruña");
            assertThat(w.getPais())
                    .as("pais comes from projection.country() when projection is present")
                    .isEqualTo("España");
        }

        @Test
        @DisplayName("Without projection: pob/estado/pais stay at the entity default (projection is the SOLE source)")
        void toEntity_without_projection_skips_pob_estado_pais() {
            Address address = aValidAddress("Madrid", "28013");
            CustomerIdentification identification = aValidIdentification();
            // The Mother has pob="MADRID", estado="MADRID", pais="ESPAÑA" as
            // defaults. Verify that toEntity does NOT overwrite them when the
            // projection is absent — the projection is the source, not the
            // domain address.
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(8200101)
                    .build();
            assertThat(entity.getAddress().getPob()).isEqualTo("MADRID");
            assertThat(entity.getAddress().getEstado()).isEqualTo("MADRID");
            assertThat(entity.getAddress().getPais()).isEqualTo("ESPAÑA");

            CustomerAddressMapper.toEntity(entity, address, null, identification);

            CustomerEntityAddress w = entity.getAddress();
            assertThat(w.getCal2())
                    .as("cal2 is written regardless of projection presence (from address.city())")
                    .isEqualTo("Madrid");
            assertThat(w.getCodpos())
                    .as("codpos is written regardless of projection presence (from address.postalCode())")
                    .isEqualTo("28013");
            assertThat(w.getPob())
                    .as("pob MUST stay untouched when projection is null — the projection is the SOLE source")
                    .isEqualTo("MADRID");
            assertThat(w.getEstado())
                    .as("estado MUST stay untouched when projection is null — the projection is the SOLE source")
                    .isEqualTo("MADRID");
            assertThat(w.getPais())
                    .as("pais MUST stay untouched when projection is null — the projection is the SOLE source")
                    .isEqualTo("ESPAÑA");
        }

        @Test
        @DisplayName("address == null is a no-op: none of cal1/cal2/codpos/pob/estado/pais/usuprop are written")
        void toEntity_null_address_is_a_noop() {
            CustomerIdentification identification = aValidIdentification();
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(8200102)
                    .build();
            // Capture the pre-invocation state to detect any silent write.
            String preCal1 = entity.getAddress().getCal1();
            String preCal2 = entity.getAddress().getCal2();
            String preCodpos = entity.getAddress().getCodpos();
            String prePob = entity.getAddress().getPob();
            String preEstado = entity.getAddress().getEstado();
            String prePais = entity.getAddress().getPais();
            String preUsuprop = entity.getAddress().getUsuprop();

            CustomerAddressMapper.toEntity(entity, null, SPANISH_PROJECTION, identification);

            assertThat(entity.getAddress().getCal1())
                    .as("cal1 must stay on its entity default when address is null")
                    .isEqualTo(preCal1);
            assertThat(entity.getAddress().getCal2())
                    .as("cal2 must stay on its entity default when address is null")
                    .isEqualTo(preCal2);
            assertThat(entity.getAddress().getCodpos())
                    .as("codpos must stay on its entity default when address is null")
                    .isEqualTo(preCodpos);
            assertThat(entity.getAddress().getPob())
                    .as("pob must stay on its entity default when address is null — even if projection is present")
                    .isEqualTo(prePob);
            assertThat(entity.getAddress().getEstado())
                    .as("estado must stay on its entity default when address is null")
                    .isEqualTo(preEstado);
            assertThat(entity.getAddress().getPais())
                    .as("pais must stay on its entity default when address is null")
                    .isEqualTo(prePais);
            assertThat(entity.getAddress().getUsuprop())
                    .as("usuprop must stay on its entity default when address is null")
                    .isEqualTo(preUsuprop);
        }

        @Test
        @DisplayName("address.city() > 100 chars → cal2 truncated to CAL2_MAX = 100 (DDL varchar(100) cap)")
        void toEntity_cal2_truncated_to_100_chars() {
            String longCity = "C".repeat(CAL2_MAX + 30);
            Address address = aValidAddress(longCity, "28013");
            CustomerIdentification identification = aValidIdentification();
            CustomerEntity entity = new CustomerEntity();

            CustomerAddressMapper.toEntity(entity, address, SPANISH_PROJECTION, identification);

            assertThat(entity.getAddress().getCal2())
                    .hasSize(CAL2_MAX)
                    .isEqualTo(longCity.substring(0, CAL2_MAX));
        }

        @Test
        @DisplayName("projection.city/province/country overflow → pob/estado/pais truncated to their DDL caps (50/25/25)")
        void toEntity_pob_estado_pais_truncated_to_projection_lengths() {
            String longProjectionCity = "P".repeat(POB_MAX + 20);
            String longProjectionProvince = "Q".repeat(ESTADO_MAX + 10);
            String longProjectionCountry = "R".repeat(PAIS_MAX + 10);
            PostalCodeProjection projection = new PostalCodeProjection(
                    "15010", longProjectionCity, longProjectionProvince, longProjectionCountry, "ES");
            Address address = aValidAddress("A Coruña", "15010");
            CustomerIdentification identification = aValidIdentification();
            CustomerEntity entity = new CustomerEntity();

            CustomerAddressMapper.toEntity(entity, address, projection, identification);

            assertThat(entity.getAddress().getPob())
                    .hasSize(POB_MAX)
                    .isEqualTo(longProjectionCity.substring(0, POB_MAX));
            assertThat(entity.getAddress().getEstado())
                    .hasSize(ESTADO_MAX)
                    .isEqualTo(longProjectionProvince.substring(0, ESTADO_MAX));
            assertThat(entity.getAddress().getPais())
                    .hasSize(PAIS_MAX)
                    .isEqualTo(longProjectionCountry.substring(0, PAIS_MAX));
        }
    }

    // ====================================================================
    // toDomain — Wingest address columns → Address
    //
    // The method always uses the canonical bypass (ADR-007) to build the
    // sub-VOs (StreetName, City, PostalCode, Province) via
    // MappingUtils.valueObjectOrNull: a blank column yields absence (null),
    // a present column yields the VO built by its validated factory. The
    // country is delegated to
    // CountryColumnResolver.resolveCountry — the country-resolution branch is
    // covered by CountryColumnResolverTest; here we verify that
    // CustomerAddressMapper.toDomain PASSES the entity+projection and that the result
    // lands on address.country.
    // ====================================================================

    @Nested
    @DisplayName("toDomain: Wingest address columns → Address")
    class ToDomain {

        @Test
        @DisplayName("With projection: streetName = cal1 verbatim; country = projection.countryCode/country (projection wins)")
        void toDomain_with_projection_uses_projection_country_code_and_name() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(8200201)
                    .withCal1("PZ Mayor, 12, 1º A")
                    .withCal2("Madrid")
                    .withCodpos("28013")
                    .withPob("Madrid")
                    .withEstado("Madrid")
                    .withPais("España")
                    .build();
            PostalCodeProjection projection = new PostalCodeProjection(
                    "28013", "Madrid", "Madrid", "España", "ES");

            Address address = CustomerAddressMapper.toDomain(entity, projection);

            assertThat(address.streetName().value())
                    .as("cal1 lands in wholeness on streetName (no decomposition)")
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
                    .as("cal2 maps to city verbatim")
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
        @DisplayName("Without projection: country.code = 'ES' placeholder; country.name = entity.address.pais; province = entity.address.estado")
        void toDomain_without_projection_falls_back_to_entity_address_pais() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(8200202)
                    .withCal1("CL Sol 5")
                    .withCal2("Barcelona")
                    .withCodpos("08001")
                    .withPob("Barcelona")
                    .withEstado("Barcelona")
                    .withPais("ESPAÑA")
                    .build();

            Address address = CustomerAddressMapper.toDomain(entity, null);

            assertThat(address.streetName().value()).isEqualTo("CL Sol 5");
            assertThat(address.city().value()).isEqualTo("Barcelona");
            assertThat(address.postalCode().value()).isEqualTo("08001");
            assertThat(address.province().value())
                    .as("province falls back to entity.address.estado when projection is null")
                    .isEqualTo("Barcelona");
            assertThat(address.country().code().value())
                    .as("country code falls back to 'ES' placeholder when projection is null")
                    .isEqualTo("ES");
            assertThat(address.country().name())
                    .as("country name falls back to entity.address.pais when projection is null")
                    .isEqualTo("ESPAÑA");
        }

        @Test
        @DisplayName("Blank address columns build null sub-VOs without throwing (absence is null, never an empty value object)")
        void toDomain_blank_address_columns_build_null_subVOs() {
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(8200203)
                    .withCal1("")
                    .withCal2("")
                    .withCodpos("")
                    .withPob("")
                    .withEstado("")
                    .withPais("")
                    .withUsuprop("")
                    .build();

            Address address = CustomerAddressMapper.toDomain(entity, null);

            assertThat(address).isNotNull();
            assertThat(address.streetName())
                    .as("blank cal1 is absence — the streetName sub-VO is null, not a value object holding ''")
                    .isNull();
            assertThat(address.city())
                    .as("blank cal2 is absence — the city sub-VO is null, not a value object holding ''")
                    .isNull();
            assertThat(address.postalCode())
                    .as("blank codpos is absence — the postalCode sub-VO is null, not a value object holding ''")
                    .isNull();
            assertThat(address.province())
                    .as("blank estado is absence — the province sub-VO is null, not a value object holding ''")
                    .isNull();
            assertThat(address.country().code().value())
                    .as("Without projection and without a persisted pais, the code is the ES placeholder")
                    .isEqualTo("ES");
            assertThat(address.country().name())
                    .as("Without projection and without a persisted pais, the name is null (CountryColumnResolver fallback)")
                    .isNull();
        }

        @Test
        @DisplayName("cal1 = 'PZ Mayor, 12, 1º A' lands in wholeness on streetName (no split on commas/digits)")
        void toDomain_cal1_lands_in_wholeness_on_streetName() {
            String composedCal1 = "PZ Mayor, 12, 1º A";
            CustomerEntity entity = CustomerEntityMother.aValidCustomer()
                    .withCodcli(8200204)
                    .withCal1(composedCal1)
                    .withCal2("Madrid")
                    .withCodpos("28013")
                    .withPob("Madrid")
                    .withEstado("Madrid")
                    .withPais("España")
                    .build();

            Address address = CustomerAddressMapper.toDomain(entity, null);

            assertThat(address.streetName().value())
                    .as("cal1 must not be decomposed — the whole string lands on streetName")
                    .isEqualTo(composedCal1);
            // All the street sub-VOs (streetType/Number/Floor/Apartment) stay
            // null: the read path does not rebuild the composition.
            assertThat(address.streetType()).isNull();
            assertThat(address.streetNumber()).isNull();
            assertThat(address.floor()).isNull();
            assertThat(address.apartment()).isNull();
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

    private static CustomerIdentification aValidIdentification() {
        Country es = Country.create("ES", "España");
        return CustomerIdentification.create(
                Code.create(1001),
                es,
                ResidenceType.SPAIN,
                VatNumber.create(es.code(), "B12345678"),
                IdentificationType.NIF_CIF_NIE,
                PersonType.LEGAL,
                VatRegime.of("R1"),
                WithholdingRate.of(new BigDecimal("15.00")),
                false,
                LegalName.create("EMPRESA TEST S.L."),
                TradeName.create("EMPRESA TEST"),
                Activity.create(List.of("EMPP")),
                null);
    }
}