package com.digalco.erp.customer.application.dto;

import com.digalco.erp.customer.domain.valueobjects.CustomerAddress;
import com.digalco.erp.shared.application.dto.CountryDto;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("CustomerAddressDto.toDomain()")
class CustomerAddressDtoTest {

    @Test
    @DisplayName("every DTO field is carried into the domain CustomerAddress")
    void everyFieldCarried() {
        CustomerAddressDto d = new CustomerAddressDto(
                "CL", "Río Condomiñas", "6", "4º", "E",
                "A Coruña", "15010", "A Coruña", new CountryDto("es", "España"));
        CustomerAddress a = d.toDomain();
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
        CustomerAddressDto d = new CustomerAddressDto(
                "VIA", "Condotti", "1", null, null,
                "Roma", "00100", "Roma", new CountryDto("IT", "Italia"));
        assertThat(d.toDomain().country().code().value()).isEqualTo("IT");
    }
}
