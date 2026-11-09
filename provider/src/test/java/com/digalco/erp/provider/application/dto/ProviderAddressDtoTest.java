package com.digalco.erp.provider.application.dto;

import com.digalco.erp.provider.testutil.Provider3366;
import com.digalco.erp.shared.application.dto.CountryDto;
import com.digalco.erp.shared.domain.valueobjects.address.Address;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.name.InvalidNameException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("ProviderAddressDto.toDomain()")
class ProviderAddressDtoTest {

    // The canonical address of this file is the real address of the provider 3366:
    // a single street line with no street type, no street number, no floor and no apartment.
    private static ProviderAddressDto baseDto(String city) {
        return new ProviderAddressDto(
                null, Provider3366.STREET, null, null, null,
                city, Provider3366.POSTAL_CODE, Provider3366.PROVINCE,
                new CountryDto(Provider3366.COUNTRY_CODE, Provider3366.COUNTRY_NAME));
    }

    @Nested
    @DisplayName("from(domain) round-trip")
    class FromDomainRoundTrip {

        @Test
        @DisplayName("every DTO field is carried into the domain Address")
        void everyFieldCarried() {
            ProviderAddressDto d = baseDto(Provider3366.CITY);
            Address a = d.toDomain();
            assertThat(a.streetName().value()).isEqualTo(Provider3366.STREET);
            assertThat(a.city().value()).isEqualTo(Provider3366.CITY);
            assertThat(a.postalCode().value()).isEqualTo(Provider3366.POSTAL_CODE);
            assertThat(a.province().value()).isEqualTo(Provider3366.PROVINCE);
            assertThat(a.country()).isEqualTo(
                    Country.create(Provider3366.COUNTRY_CODE, Provider3366.COUNTRY_NAME));
            assertThat(a.streetType())
                    .as("the real address has no street type")
                    .isNull();
            assertThat(a.streetNumber())
                    .as("the street number belongs to the street name of the real address")
                    .isNull();
            assertThat(a.floor()).isNull();
            assertThat(a.apartment()).isNull();
        }

        @Test
        @DisplayName("a street type, a street number, a floor and an apartment are carried verbatim")
        void streetTypeNumberFloorAndApartmentCarried() {
            ProviderAddressDto d = new ProviderAddressDto(
                    "CL", "Río Condomiñas", "6", "4º", "E",
                    "A Coruña", "15010", "A Coruña", new CountryDto("es", "España"));
            Address a = d.toDomain();
            assertThat(a.streetType().value()).isEqualTo("CL");
            assertThat(a.streetName().value()).isEqualTo("Río Condomiñas");
            assertThat(a.streetNumber().value()).isEqualTo("6");
            assertThat(a.floor().value()).isEqualTo("4º");
            assertThat(a.apartment().value()).isEqualTo("E");
        }

        @Test
        @DisplayName("address.country.countryCode 'es' is upper-cased to 'ES' by the Country VO")
        void lowercaseCountryCodeUpperCased() {
            ProviderAddressDto d = new ProviderAddressDto(
                    "VIA", "Condotti", "1", null, null,
                    "Roma", "00100", "Roma", new CountryDto("IT", "Italia"));
            assertThat(d.toDomain().country().code().value()).isEqualTo("IT");
        }
    }

    @Nested
    @DisplayName("toDomain() validation propagation")
    class ValidationPropagation {

        @Test
        @DisplayName("blank city in DTO raises InvalidNameException (city invariant)")
        void blankCityRejected() {
            assertThatThrownBy(() -> baseDto("").toDomain())
                    .isInstanceOf(InvalidNameException.class)
                    .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                            .isEqualTo("city"));
        }
    }

    @Nested
    @DisplayName("from(domain) null-safe projection")
    class FromDomainNullSafe {

        @Test
        @DisplayName("Absent sub-VOs project to null fields instead of throwing")
        void absentSubVOs_project_to_nulls() {
            Address address = new Address(
                    null, null, null, null, null,
                    null, null, null,
                    Country.create(Provider3366.COUNTRY_CODE, Provider3366.COUNTRY_NAME));

            ProviderAddressDto dto = ProviderAddressDto.from(address);

            assertThat(dto.streetName()).isNull();
            assertThat(dto.city()).isNull();
            assertThat(dto.postalCode()).isNull();
            assertThat(dto.province()).isNull();
            assertThat(dto.country().countryCode()).isEqualTo(Provider3366.COUNTRY_CODE);
        }
    }
}
