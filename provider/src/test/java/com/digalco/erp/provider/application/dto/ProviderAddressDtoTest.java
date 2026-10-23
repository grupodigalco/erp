package com.digalco.erp.provider.application.dto;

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

    private static ProviderAddressDto baseDto(String city) {
        return new ProviderAddressDto(
                "CL", "Río Condomiñas", "6", "4º", "E",
                city, "15010", "A Coruña", new CountryDto("es", "España"));
    }

    @Nested
    @DisplayName("from(domain) round-trip")
    class FromDomainRoundTrip {

        @Test
        @DisplayName("every DTO field is carried into the domain Address")
        void everyFieldCarried() {
            ProviderAddressDto d = baseDto("A Coruña");
            Address a = d.toDomain();
            assertThat(a.streetType().value()).isEqualTo("CL");
            assertThat(a.streetName().value()).isEqualTo("Río Condomiñas");
            assertThat(a.streetNumber().value()).isEqualTo("6");
            assertThat(a.floor().value()).isEqualTo("4º");
            assertThat(a.apartment().value()).isEqualTo("E");
            assertThat(a.city().value()).isEqualTo("A Coruña");
            assertThat(a.postalCode().value()).isEqualTo("15010");
            assertThat(a.province().value()).isEqualTo("A Coruña");
            assertThat(a.country()).isEqualTo(Country.create("ES", "España"));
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
                    Country.create("ES", "España"));

            ProviderAddressDto dto = ProviderAddressDto.from(address);

            assertThat(dto.streetName()).isNull();
            assertThat(dto.city()).isNull();
            assertThat(dto.postalCode()).isNull();
            assertThat(dto.province()).isNull();
            assertThat(dto.country().countryCode()).isEqualTo("ES");
        }
    }
}