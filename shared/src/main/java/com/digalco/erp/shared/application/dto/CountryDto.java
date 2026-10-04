package com.digalco.erp.shared.application.dto;

import com.digalco.erp.shared.domain.valueobjects.Country;

public record CountryDto(

        String countryCode,

        String name
) {

    public static CountryDto from(Country country) {
        if (country == null) {
            return null;
        }
        return new CountryDto(country.code().value(), country.name());
    }
}